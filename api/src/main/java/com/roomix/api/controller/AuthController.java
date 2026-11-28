package com.roomix.api.controller;

import com.roomix.api.dto.common.ApiResponseDto;
import com.roomix.api.dto.request.LoginRequestDto;
import com.roomix.api.dto.request.RegisterRequestDto;
import com.roomix.api.dto.response.AuthResponseDto;
import com.roomix.api.dto.request.ForgotPasswordRequestDto;
import com.roomix.api.dto.request.ResetPasswordRequestDto;
import com.roomix.api.service.AccountService;
import com.roomix.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.roomix.api.dto.request.GoogleLoginRequestDto;
import com.roomix.api.dto.response.GoogleConfigResponseDto;
import com.roomix.api.dto.response.GoogleLoginResponseDto;
import com.roomix.api.service.GoogleAuthService;
import com.roomix.api.security.supabase.SupabaseTokenVerifier;

@RestController
@RequestMapping({"/api/v1/auth", "/api/auth"})
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Endpoints de Login y Registro de Usuarios")
public class AuthController {

    private final AuthService authService;
    private final AccountService accountService;
    private final GoogleAuthService googleAuthService;
    private final SupabaseTokenVerifier supabaseTokenVerifier;

    @PostMapping("/register")
    @Operation(summary = "Registro de usuario", description = "Registra un nuevo Propietario o Inquilino en el sistema.")
    public ResponseEntity<ApiResponseDto<Void>> register(@Valid @RequestBody RegisterRequestDto request) {
        authService.register(request);
        return new ResponseEntity<>(ApiResponseDto.success("Revisa tu correo para verificar tu cuenta.", null), HttpStatus.CREATED);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponseDto<Void>> verifyOtp(@Valid @RequestBody com.roomix.api.dto.request.VerifyOtpRequestDto request) {
        authService.verifyOtp(request.getEmail(), request.getCode());
        return ResponseEntity.ok(ApiResponseDto.success("Correo verificado. Ya puedes iniciar sesi?n.", null));
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<ApiResponseDto<Void>> resendOtp(@Valid @RequestBody ForgotPasswordRequestDto request) {
        authService.resendOtp(request.getEmail());
        return ResponseEntity.ok(ApiResponseDto.success("Si la cuenta est? pendiente de verificaci?n, enviamos un c?digo nuevo.", null));
    }

    @PostMapping("/login")
    @Operation(summary = "Inicio de sesión", description = "Autentica un usuario y retorna un token JWT Bearer.")
    public ResponseEntity<ApiResponseDto<AuthResponseDto>> login(@Valid @RequestBody LoginRequestDto request) {
        AuthResponseDto response = authService.login(request);
        return ResponseEntity.ok(ApiResponseDto.success("Inicio de sesión exitoso", response));
    }

    @PostMapping("/password/forgot")
    @Operation(summary = "Pedir código para restablecer la contraseña",
            description = "Envía un código de 6 dígitos (vence en 15 min). Responde igual exista o no la cuenta.")
    public ResponseEntity<ApiResponseDto<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequestDto request) {
        accountService.requestPasswordReset(request);
        return ResponseEntity.ok(ApiResponseDto.success(
                "Si el correo está registrado, te enviamos un código de 6 dígitos. Vence en 15 minutos.", null));
    }

    @PostMapping("/password/reset")
    @Operation(summary = "Restablecer la contraseña con el código",
            description = "Máximo 5 intentos por código. Cierra las sesiones abiertas.")
    public ResponseEntity<ApiResponseDto<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequestDto request) {
        accountService.resetPassword(request);
        return ResponseEntity.ok(ApiResponseDto.success(
                "Tu contraseña se actualizó. Ya puedes iniciar sesión.", null));
    }

    @GetMapping("/google/config")
    @Operation(summary = "Configuración del acceso con Google",
            description = "Indica si está activo y el Client ID con el que el navegador inicia Google Identity Services.")
    public ResponseEntity<ApiResponseDto<GoogleConfigResponseDto>> googleConfig() {
        return ResponseEntity.ok(ApiResponseDto.success("Configuración de Google", googleAuthService.config()));
    }

    @PostMapping("/google")
    @Operation(summary = "Iniciar sesión con Google",
            description = "Recibe el ID token de Google Identity Services, verifica firma, emisor, audiencia y correo verificado, "
                    + "y entrega el JWT de RoomiGo. Si la cuenta no existe y no se envía el rol, responde roleRequired=true.")
    public ResponseEntity<ApiResponseDto<GoogleLoginResponseDto>> google(@Valid @RequestBody GoogleLoginRequestDto request) {
        GoogleLoginResponseDto response = googleAuthService.login(request);
        String message = response.isRoleRequired() ? "Elige cómo usarás RoomiGo" : "Inicio de sesión con Google exitoso";
        return ResponseEntity.ok(ApiResponseDto.success(message, response));
    }

    @PostMapping("/supabase")
    @Operation(summary = "Intercambiar sesión de Supabase por una sesión de RoomiGo",
            description = "Verifica el JWT firmado por Supabase y entrega el JWT propio del backend.")
    public ResponseEntity<ApiResponseDto<GoogleLoginResponseDto>> supabase(
            @Valid @RequestBody GoogleLoginRequestDto request) {
        GoogleLoginResponseDto response = googleAuthService.loginVerified(
                supabaseTokenVerifier.verify(request.getCredential()), request);
        String message = response.isRoleRequired() ? "Completa tu registro" : "Inicio de sesión con Google exitoso";
        return ResponseEntity.ok(ApiResponseDto.success(message, response));
    }
}
