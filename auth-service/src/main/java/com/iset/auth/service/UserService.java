package com.iset.auth.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.AuthResponse;
import com.iset.auth.dto.PublicUserDto;
import com.iset.auth.dto.UpdateProfileRequest;
import com.iset.auth.dto.UserProfileDto;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.repository.UserRepository;
import com.iset.auth.security.JwtService;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public UserProfileDto getMyProfile(UUID userId) {
        User user = loadActiveUser(userId);
        return UserProfileDto.from(user);
    }

    @Transactional
    public AuthResponse updateMyProfile(UUID userId, UpdateProfileRequest request) {
        User user = loadActiveUser(userId);
        user.setFullName(request.getFullName().trim());
        user.setPhone(trimToNull(request.getPhone()));
        user.setLocation(trimToNull(request.getLocation()));
        user.setBio(trimToNull(request.getBio()));

        String newPassword = request.getNewPassword();
        if (newPassword != null && !newPassword.isBlank()) {
            if (newPassword.length() < 6 || newPassword.length() > 100) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "New password must be between 6 and 100 characters");
            }
            String currentPassword = request.getCurrentPassword();
            if (currentPassword == null || currentPassword.isBlank()
                    || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Current password is incorrect");
            }
            user.setPasswordHash(passwordEncoder.encode(newPassword));
        }

        User saved = userRepository.save(user);
        String freshToken = jwtService.generateToken(saved);
        return new AuthResponse(
                freshToken,
                "Bearer",
                jwtService.getExpirationSeconds(),
                UserProfileDto.from(saved));
    }

    @Transactional(readOnly = true)
    public PublicUserDto getPublicProfile(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
        return PublicUserDto.from(user);
    }

    private User loadActiveUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "User account is not active");
        }
        return user;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
