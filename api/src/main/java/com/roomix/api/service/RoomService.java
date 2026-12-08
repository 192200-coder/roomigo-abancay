package com.roomix.api.service;

import com.roomix.api.dto.common.PageResponseDto;
import com.roomix.api.dto.request.RoomFilterDto;
import com.roomix.api.dto.request.RoomRequestDto;
import com.roomix.api.dto.response.RoomResponseDto;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface RoomService {
    RoomResponseDto createRoom(RoomRequestDto request, String ownerEmail);
    /** Detalle con la galería completa de fotos. */
    RoomResponseDto getRoomById(Long id);

    /** Detalle completo en cualquier estado (también oculta o en revisión), para su propietario o un administrador. */
    RoomResponseDto getRoomForManagement(Long id, String userEmail);

    /** Foto guardada de la publicación ({@code main} o la posición en la galería), tal como está en la base. */
    java.util.Optional<String> getStoredPhoto(Long roomId, String slot);
    /** Todas las habitaciones de las propiedades del propietario, en cualquier estado. */
    List<RoomResponseDto> getRoomsByOwner(String ownerEmail);
    PageResponseDto<RoomResponseDto> searchRooms(RoomFilterDto filter, Pageable pageable);
    RoomResponseDto updateRoomStatus(Long id, String status, String ownerEmail);
    List<RoomResponseDto> getPendingRooms();
    List<RoomResponseDto> getAllRoomsForAdmin();
    RoomResponseDto approveRoom(Long id, String adminEmail);
    RoomResponseDto rejectRoom(Long id, String adminEmail, String reason);
    RoomResponseDto updateRoomLocation(Long id, java.util.Map<String, String> locationData, String adminEmail);
    /** Solo el propietario de la publicación o un administrador. */
    RoomResponseDto updateRoom(Long id, RoomRequestDto request, String userEmail);
    /** Solo el propietario de la publicación o un administrador. */
    void deleteRoom(Long id, String userEmail);
}

