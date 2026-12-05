package com.roomix.api.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

/**
 * Datos editables de la cuenta. El correo no se cambia (identifica la cuenta y el inicio de sesión).
 * Cambiar el teléfono exige confirmar que eres tú: con {@code currentPassword} o, si entras con Google, con
 * {@code googleCredential} (un ID token recién emitido para tu mismo correo). Es el dato que ven los demás para
 * contactarte.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateProfileRequestDto {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 2, max = 50, message = "El nombre debe tener entre 2 y 50 caracteres")
    private String firstName;

    @NotBlank(message = "El apellido es obligatorio")
    @Size(min = 2, max = 50, message = "El apellido debe tener entre 2 y 50 caracteres")
    private String lastName;

    /** Móvil peruano con o sin +51 y espacios (se normaliza en el servicio); vacío = sin teléfono. */
    @Size(max = 20, message = PasswordRules.PHONE_MESSAGE)
    private String phone;

    /** Foto en data URL (jpeg/png/webp) o URL https; vacío = quitar la foto. */
    private String profileImage;

    /** Obligatoria solo si cambia el teléfono (o, en su lugar, googleCredential). */
    private String currentPassword;

    /** ID token de Google recién emitido: confirma el cambio en cuentas que entran con Google. */
    private String googleCredential;
}
