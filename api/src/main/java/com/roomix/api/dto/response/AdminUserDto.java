package com.roomix.api.dto.response;

import com.roomix.api.entity.enums.UserStatus;
import lombok.*;

import java.time.LocalDateTime;

/** Una cuenta en la lista de usuarios del administrador. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserDto {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String profileImage;
    private String role;
    private UserStatus status;
    private LocalDateTime createdAt;
    /** Motivo anotado al suspender (null si está activa). */
    private String suspensionReason;
    /** Publicaciones que tiene como propietario (aunque hoy esté en modo inquilino). */
    private long publicationCount;
}
