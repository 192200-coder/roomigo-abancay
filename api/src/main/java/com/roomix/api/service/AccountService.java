package com.roomix.api.service;

import com.roomix.api.dto.request.ChangePasswordRequestDto;
import com.roomix.api.dto.request.ForgotPasswordRequestDto;
import com.roomix.api.dto.request.ResetPasswordRequestDto;
import com.roomix.api.dto.request.UpdateProfileRequestDto;
import com.roomix.api.dto.response.AuthResponseDto;
import com.roomix.api.dto.response.UserResponseDto;

/** Cuenta del usuario: perfil, cambio de contraseña y recuperación por código. */
public interface AccountService {
    UserResponseDto getProfile(String email);
    UserResponseDto updateProfile(String email, UpdateProfileRequestDto request);
    /** Cambia la contraseña y devuelve un token nuevo: los anteriores dejan de valer. */
    AuthResponseDto changePassword(String email, ChangePasswordRequestDto request);
    void requestPasswordReset(ForgotPasswordRequestDto request);
    void resetPassword(ResetPasswordRequestDto request);
}
