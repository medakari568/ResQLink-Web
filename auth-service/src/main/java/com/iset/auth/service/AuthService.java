package com.iset.auth.service;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.AuthResponse;
import com.iset.auth.dto.ForgotPasswordRequest;
import com.iset.auth.dto.ForgotPasswordResponse;
import com.iset.auth.dto.LoginRequest;
import com.iset.auth.dto.MessageResponse;
import com.iset.auth.dto.RefreshTokenRequest;
import com.iset.auth.dto.RegisterRequest;
import com.iset.auth.dto.ResetPasswordRequest;
import com.iset.auth.dto.UserProfileDto;
import com.iset.auth.entity.Association;
import com.iset.auth.entity.PasswordResetToken;
import com.iset.auth.entity.RefreshToken;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.UserRole;
import com.iset.auth.enums.VerificationStatus;
import com.iset.auth.repository.AssociationRepository;
import com.iset.auth.repository.PasswordResetTokenRepository;
import com.iset.auth.repository.RefreshTokenRepository;
import com.iset.auth.repository.UserRepository;
import com.iset.auth.security.JwtService;

@Service
public class AuthService {

    private static final long REFRESH_EXPIRATION_SECONDS = 604800L;

    private final UserRepository userRepository;
    private final AssociationRepository associationRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            AssociationRepository associationRepository,
            PasswordResetTokenRepository resetTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this(userRepository, associationRepository, resetTokenRepository, null, passwordEncoder, jwtService);
    }

    @Autowired
    public AuthService(
            UserRepository userRepository,
            AssociationRepository associationRepository,
            PasswordResetTokenRepository resetTokenRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.associationRepository = associationRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrator accounts cannot be created via public registration");
        }

        String normalizedEmail = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists");
        }

        Association association = null;
        if (request.getRole() == UserRole.COORDINATOR) {
            String associationName = trimToNull(request.getAssociationName());
            if (associationName == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Association name is required for coordinator accounts");
            }
            Association newAssociation = new Association();
            newAssociation.setName(associationName);
            newAssociation.setRegistrationNumber(trimToNull(request.getRegistrationNumber()));
            newAssociation.setDescription(trimToNull(request.getAssociationDescription()));
            newAssociation.setVerificationStatus(VerificationStatus.PENDING);
            association = associationRepository.save(newAssociation);
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setPhone(trimToNull(request.getPhone()));
        user.setLocation(trimToNull(request.getLocation()));
        user.setRole(request.getRole());
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setAssociation(association);

        User saved = userRepository.save(user);
        return buildAuthResponse(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        if (user.getAccountStatus() == AccountStatus.SUSPENDED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Your account has been suspended");
        }
        if (user.getAccountStatus() == AccountStatus.DELETED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Your account has been deleted");
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        if (refreshTokenRepository == null) {
            throw new IllegalStateException("RefreshTokenRepository is not configured");
        }
        String rawToken = request == null ? null : trimToNull(request.getRefreshToken());
        if (rawToken == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }

        RefreshToken stored = refreshTokenRepository.findByToken(rawToken)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        if (stored.isRevoked()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Refresh token has been revoked");
        }
        if (stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Refresh token has expired");
        }

        User user = stored.getUser();
        if (user == null || user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Your account is not active");
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        return buildAuthResponse(user);
    }

    @Transactional
    public void logout(RefreshTokenRequest request) {
        if (refreshTokenRepository == null || request == null) {
            return;
        }
        String rawToken = trimToNull(request.getRefreshToken());
        if (rawToken == null) {
            return;
        }
        refreshTokenRepository.findByToken(rawToken).ifPresent(stored -> {
            if (!stored.isRevoked()) {
                stored.setRevoked(true);
                refreshTokenRepository.save(stored);
            }
        });
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No account found with this email"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Cannot reset password for an inactive account");
        }

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setToken(UUID.randomUUID().toString());
        resetToken.setUser(user);
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        resetToken.setUsed(false);

        PasswordResetToken saved = resetTokenRepository.save(resetToken);
        return new ForgotPasswordResponse(
                "Password reset token generated",
                saved.getToken(),
                saved.getExpiresAt());
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        PasswordResetToken resetToken = resetTokenRepository
                .findByToken(request.getToken().trim())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Reset token not found"));

        if (resetToken.isUsed()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Reset token has already been used");
        }
        if (resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Reset token has expired");
        }

        User user = resetToken.getUser();
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Cannot reset password for an inactive account");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetToken.setUsed(true);
        resetTokenRepository.save(resetToken);

        return new MessageResponse("Password has been reset successfully");
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = jwtService.generateToken(user);
        String refreshTokenValue = null;
        Long refreshExpiresInSeconds = null;
        if (refreshTokenRepository != null) {
            RefreshToken refreshToken = new RefreshToken();
            refreshToken.setToken(UUID.randomUUID().toString());
            refreshToken.setUser(user);
            refreshToken.setExpiresAt(LocalDateTime.now().plusSeconds(REFRESH_EXPIRATION_SECONDS));
            refreshToken.setRevoked(false);
            RefreshToken saved = refreshTokenRepository.save(refreshToken);
            refreshTokenValue = saved.getToken();
            refreshExpiresInSeconds = REFRESH_EXPIRATION_SECONDS;
        }
        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                UserProfileDto.from(user),
                refreshTokenValue,
                refreshExpiresInSeconds);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
