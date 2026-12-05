package com.roomix.api.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequestDto {

    /** La contraseña actual; quien entra con Google y nunca creó una confirma con googleCredential. */
    private String currentPassword;

    /** ID token de Google recién emitido para el mismo correo (alternativa a currentPassword). */
    private String googleCredential;

    @NotBlank(message = "La nueva contraseña es obligatoria")
    @Size(min = PasswordRules.MIN_LENGTH, max = 72, message = PasswordRules.LENGTH_MESSAGE)
    @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.PATTERN_MESSAGE)
    private String newPassword;
}
