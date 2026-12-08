package com.roomix.api.service;

import com.roomix.api.dto.response.AdminActionDto;
import com.roomix.api.dto.response.AdminUserDto;
import com.roomix.api.dto.response.RoomResponseDto;
import com.roomix.api.entity.enums.UserRole;
import com.roomix.api.entity.enums.UserStatus;

import java.util.List;

/** Gestión de cuentas desde el panel de administración y su bitácora. */
public interface AdminUserService {

    List<AdminUserDto> listUsers();

    /**
     * Suspende o reactiva una cuenta. Al suspender a quien publica, sus publicaciones disponibles se ocultan; al
     * reactivarla vuelven las que se ocultaron por la suspensión. No aplica a la propia cuenta ni a administradores.
     */
    AdminUserDto changeStatus(Long userId, UserStatus status, String reason, String adminEmail);

    /** Cambia entre inquilino y propietario. Los administradores no se crean ni se degradan desde el panel. */
    AdminUserDto changeRole(Long userId, UserRole role, String adminEmail);

    List<RoomResponseDto> roomsOf(Long userId);

    List<AdminActionDto> recentActions(int limit);
}
