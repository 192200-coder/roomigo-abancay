package com.roomix.api.service.impl;

import com.roomix.api.audit.AdminAudit;
import com.roomix.api.dto.response.AdminActionDto;
import com.roomix.api.dto.response.AdminUserDto;
import com.roomix.api.dto.response.RoomResponseDto;
import com.roomix.api.entity.AdminAction;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.AdminActionType;
import com.roomix.api.entity.enums.RoomStatus;
import com.roomix.api.entity.enums.UserRole;
import com.roomix.api.entity.enums.UserStatus;
import com.roomix.api.exception.BadRequestException;
import com.roomix.api.exception.ConflictException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.mapper.RoomMapper;
import com.roomix.api.repository.AdminActionRepository;
import com.roomix.api.repository.RoleRepository;
import com.roomix.api.repository.RoomRepository;
import com.roomix.api.repository.UserRepository;
import com.roomix.api.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    static final int MAX_ACTIONS = 500;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RoomRepository roomRepository;
    private final AdminActionRepository actionRepository;
    private final RoomMapper roomMapper;
    private final AdminAudit audit;

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers() {
        Map<Long, Long> publications = new HashMap<>();
        for (Object[] row : roomRepository.countRoomsByOwner()) {
            publications.put((Long) row[0], (Long) row[1]);
        }
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(user -> toDto(user, publications.getOrDefault(user.getId(), 0L)))
                .toList();
    }

    @Override
    @Transactional
    public AdminUserDto changeStatus(Long userId, UserStatus status, String reason, String adminEmail) {
        if (status != UserStatus.ACTIVE && status != UserStatus.SUSPENDED) {
            throw new BadRequestException("Solo se puede suspender o reactivar una cuenta.");
        }
        User user = manageableUser(userId, adminEmail);
        if (user.getStatus() == status) {
            return toDto(user, roomRepository.findByPropertyOwnerIdOrderByCreatedAtDesc(userId).size());
        }

        List<Room> rooms = roomRepository.findByPropertyOwnerIdOrderByCreatedAtDesc(userId);
        int changed = 0;
        if (status == UserStatus.SUSPENDED) {
            String clean = reason == null || reason.isBlank() ? null : reason.strip();
            user.setSuspensionReason(clean);
            // Sus publicaciones visibles salen del catálogo mientras dure la suspensión.
            for (Room room : rooms) {
                if (room.getStatus() == RoomStatus.AVAILABLE) {
                    room.setStatus(RoomStatus.MAINTENANCE);
                    room.setHiddenBySuspension(true);
                    changed++;
                }
            }
        } else {
            user.setSuspensionReason(null);
            // Vuelven solo las que ocultó la suspensión; las que ocultó el propietario siguen ocultas.
            for (Room room : rooms) {
                if (room.isHiddenBySuspension()) {
                    if (room.getStatus() == RoomStatus.MAINTENANCE) {
                        room.setStatus(RoomStatus.AVAILABLE);
                        changed++;
                    }
                    room.setHiddenBySuspension(false);
                }
            }
        }
        user.setStatus(status);
        roomRepository.saveAll(rooms);
        User saved = userRepository.save(user);

        boolean suspended = status == UserStatus.SUSPENDED;
        String detail = suspended
                ? joinDetail(saved.getSuspensionReason(), changed == 0 ? null
                        : changed == 1 ? "1 publicación oculta" : changed + " publicaciones ocultas")
                : changed == 0 ? null
                        : changed == 1 ? "1 publicación volvió a publicarse" : changed + " publicaciones volvieron a publicarse";
        audit.record(adminEmail, suspended ? AdminActionType.USER_SUSPENDED : AdminActionType.USER_REACTIVATED,
                AdminAudit.USER, saved.getId(), label(saved), detail);
        log.info("Cuenta {} {} por {} ({} publicaciones cambiaron).", saved.getId(),
                suspended ? "suspendida" : "reactivada", adminEmail, changed);
        return toDto(saved, rooms.size());
    }

    @Override
    @Transactional
    public AdminUserDto changeRole(Long userId, UserRole role, String adminEmail) {
        if (role != UserRole.ROLE_TENANT && role != UserRole.ROLE_OWNER) {
            throw new BadRequestException("Desde el panel solo se cambia entre inquilino y propietario.");
        }
        User user = manageableUser(userId, adminEmail);
        UserRole previous = user.getRole().getName();
        if (previous != role) {
            // Como en «Mi cuenta»: publicaciones y reservas no se tocan; el rol se lee de la base en cada petición.
            user.setRole(roleRepository.findByName(role)
                    .orElseThrow(() -> new ResourceNotFoundException("El rol especificado no existe.")));
            user = userRepository.save(user);
            audit.record(adminEmail, AdminActionType.USER_ROLE_CHANGED, AdminAudit.USER, user.getId(), label(user),
                    roleName(previous) + " → " + roleName(role));
        }
        return toDto(user, roomRepository.findByPropertyOwnerIdOrderByCreatedAtDesc(userId).size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomResponseDto> roomsOf(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Usuario no encontrado.");
        }
        return roomRepository.findByPropertyOwnerIdOrderByCreatedAtDesc(userId).stream()
                .map(roomMapper::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminActionDto> recentActions(int limit) {
        int size = Math.max(1, Math.min(limit, MAX_ACTIONS));
        return actionRepository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, size)).stream()
                .map(AdminUserServiceImpl::toDto)
                .toList();
    }

    /** La cuenta existe, no es la del propio administrador y no es de otro administrador. */
    private User manageableUser(Long userId, String adminEmail) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado."));
        if (user.getEmail().equalsIgnoreCase(adminEmail)) {
            throw new ConflictException("No puedes cambiar tu propia cuenta desde aquí.");
        }
        if (user.getRole() != null && user.getRole().getName() == UserRole.ROLE_ADMIN) {
            throw new ConflictException("Las cuentas de administración no se suspenden ni cambian de rol desde el panel.");
        }
        return user;
    }

    private static AdminUserDto toDto(User user, long publications) {
        return AdminUserDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .profileImage(user.getProfileImage())
                .role(user.getRole() != null ? user.getRole().getName().name() : null)
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .suspensionReason(user.getSuspensionReason())
                .publicationCount(publications)
                .build();
    }

    private static AdminActionDto toDto(AdminAction action) {
        return AdminActionDto.builder()
                .id(action.getId())
                .adminEmail(action.getAdminEmail())
                .action(action.getAction())
                .targetType(action.getTargetType())
                .targetId(action.getTargetId())
                .targetLabel(action.getTargetLabel())
                .detail(action.getDetail())
                .createdAt(action.getCreatedAt())
                .build();
    }

    private static String label(User user) {
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).strip();
        return name.isEmpty() ? user.getEmail() : name + " (" + user.getEmail() + ")";
    }

    private static String roleName(UserRole role) {
        return switch (role) {
            case ROLE_TENANT -> "Inquilino";
            case ROLE_OWNER -> "Propietario";
            case ROLE_ADMIN -> "Administrador";
        };
    }

    private static String joinDetail(String first, String second) {
        if (first == null) return second;
        if (second == null) return first;
        return first + " · " + second;
    }
}
