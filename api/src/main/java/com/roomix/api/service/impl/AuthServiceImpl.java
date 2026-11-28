package com.roomix.api.service.impl;

import com.roomix.api.dto.request.LoginRequestDto;
import com.roomix.api.dto.request.RegisterRequestDto;
import com.roomix.api.dto.response.AuthResponseDto;
import com.roomix.api.entity.Role;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.UserRole;
import com.roomix.api.entity.enums.UserStatus;
import com.roomix.api.exception.ConflictException;
import com.roomix.api.exception.BadRequestException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.mapper.UserMapper;
import com.roomix.api.repository.RoleRepository;
import com.roomix.api.repository.UserRepository;
import com.roomix.api.security.JwtTokenProvider;
import com.roomix.api.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roomix.api.exception.UnauthorizedException;


@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final AuthenticationManager authenticationManager;
    private final UserMapper userMapper;
    private final com.roomix.api.service.EmailService emailService;
    private final java.security.SecureRandom otpRandom = new java.security.SecureRandom();
    private final com.roomix.api.security.LoginAttemptService loginAttemptService;
    private final com.roomix.api.security.InputSanitizer inputSanitizer;

    @Override
    @Transactional
    public void register(RegisterRequestDto request) {
        if (request.getRole() != UserRole.ROLE_OWNER && request.getRole() != UserRole.ROLE_TENANT) {
            throw new BadRequestException("Solo se permite el registro de inquilinos y propietarios.");
        }
        String cleanEmail = request.getEmail().toLowerCase().trim();
        if (userRepository.existsByEmail(cleanEmail)) {
            throw new ConflictException("El correo electrónico ya se encuentra registrado.");
        }

        Role role = roleRepository.findByName(request.getRole())
                .orElseThrow(() -> new ResourceNotFoundException("El rol especificado no existe."));

        User user = User.builder()
                .firstName(inputSanitizer.sanitizeText(request.getFirstName()))
                .lastName(inputSanitizer.sanitizeText(request.getLastName()))
                .email(cleanEmail)
                .password(passwordEncoder.encode(request.getPassword()))
                .phone(inputSanitizer.sanitizeText(request.getPhone()))
                .role(role)
                .emailVerified(false)
                .status(UserStatus.ACTIVE)
                .build();

        issueOtp(user);
        userRepository.save(user);
    }

    private void issueOtp(User user) {
        String code = String.format(java.util.Locale.ROOT, "%06d", otpRandom.nextInt(1000000));
        user.setOtpCode(passwordEncoder.encode(code));
        user.setOtpExpiresAt(java.time.LocalDateTime.now().plusMinutes(10));
        emailService.sendVerificationCode(user.getEmail(), user.getFirstName(), code);
    }

    @Override
    @Transactional
    public void verifyOtp(String email, String code) {
        User user = userRepository.findByEmail(email.toLowerCase(java.util.Locale.ROOT).trim())
                .orElseThrow(() -> new BadRequestException("Código inválido o vencido."));
        if (user.isEmailVerified() || user.getOtpCode() == null || user.getOtpExpiresAt() == null
                || !user.getOtpExpiresAt().isAfter(java.time.LocalDateTime.now())
                || !passwordEncoder.matches(code, user.getOtpCode())) {
            throw new BadRequestException("Código inválido o vencido.");
        }
        user.setEmailVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiresAt(null);
    }

    @Override
    @Transactional
    public void resendOtp(String email) {
        userRepository.findByEmail(email.toLowerCase(java.util.Locale.ROOT).trim()).ifPresent(user -> {
            if (!user.isEmailVerified()) {
                issueOtp(user);
            }
        });
    }

    @Override
    public AuthResponseDto login(LoginRequestDto request) {
        String normalizedEmail = request.getEmail().toLowerCase().trim();

        if (loginAttemptService.isBlocked(normalizedEmail)) {
            int remaining = loginAttemptService.getRemainingMinutes(normalizedEmail);
            throw new UnauthorizedException("Demasiados intentos fallidos. Su cuenta ha sido bloqueada temporalmente por seguridad. Reintente en " + remaining + " minuto(s).");
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
            );
            loginAttemptService.loginSucceeded(normalizedEmail);
        } catch (org.springframework.security.core.AuthenticationException ex) {
            loginAttemptService.loginFailed(normalizedEmail);
            throw ex;
        }

        String token = tokenProvider.generateToken(authentication);

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado."));

        if (!user.isEmailVerified()) {
            throw new UnauthorizedException("Verifica tu correo electrónico antes de iniciar sesión.");
        }

        return AuthResponseDto.builder()
                .accessToken(token)
                .user(userMapper.toDto(user))
                .build();
    }
}
