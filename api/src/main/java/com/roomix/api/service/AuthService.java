package com.roomix.api.service;

import com.roomix.api.dto.request.LoginRequestDto;
import com.roomix.api.dto.request.RegisterRequestDto;
import com.roomix.api.dto.response.AuthResponseDto;

public interface AuthService {
    void register(RegisterRequestDto request);
    void verifyOtp(String email, String code);
    void resendOtp(String email);
    AuthResponseDto login(LoginRequestDto request);
}
