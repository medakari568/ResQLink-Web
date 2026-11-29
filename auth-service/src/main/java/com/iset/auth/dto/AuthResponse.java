package com.iset.auth.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserProfileDto user,
        String refreshToken,
        Long refreshExpiresInSeconds) {

    public AuthResponse(
            String token,
            String tokenType,
            long expiresInSeconds,
            UserProfileDto user) {
        this(token, tokenType, expiresInSeconds, user, null, null);
    }
}
