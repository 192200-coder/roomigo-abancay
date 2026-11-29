package com.roomix.api.dto.request;

import com.roomix.api.entity.enums.UserRole;
import com.roomix.api.validation.ValidEmailDomain;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterRequestDto {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 2, max = 50, message = "El nombre debe tener entre 2 y 50 caracteres")
    private String firstName;

    @NotBlank(message = "El apellido es obligatorio")
    @Size(min = 2, max = 50, message = "El apellido debe tener entre 2 y 50 caracteres")
    private String lastName;

    @NotBlank(message = "El correo electrónico es obligatorio")
    @Email(message = "Debe proporcionar un correo electrónico válido")
    @Size(max = 254, message = "El correo no puede superar los 254 caracteres")
    @ValidEmailDomain
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = PasswordRules.MIN_LENGTH, message = PasswordRules.LENGTH_MESSAGE)
    @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.PATTERN_MESSAGE)
    private String password;

    @NotBlank(message = "El teléfono móvil es obligatorio")
    @Pattern(
            regexp = "^(?:\\+51\\s?)?9\\d{2}\\s?\\d{3}\\s?\\d{3}$",
            message = "El teléfono debe tener 9 dígitos y puede incluir el prefijo +51")
    private String phone;

    @NotNull(message = "El rol es obligatorio")
    private UserRole role; // ROLE_OWNER o ROLE_TENANT
}
