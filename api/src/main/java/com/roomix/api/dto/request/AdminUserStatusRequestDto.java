package com.roomix.api.dto.request;

import com.roomix.api.entity.enums.UserStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/** Suspender (SUSPENDED) o reactivar (ACTIVE) una cuenta desde el panel de administración. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserStatusRequestDto {

    @NotNull(message = "Indica si la cuenta queda activa o suspendida.")
    private UserStatus status;

    @Size(max = 300, message = "El motivo admite hasta 300 caracteres.")
    private String reason;
}
