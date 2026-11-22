package com.iset.auth.dto;

import java.util.UUID;

import com.iset.auth.entity.User;
import com.iset.auth.enums.UserRole;

public record PublicUserDto(
        UUID id,
        String fullName,
        UserRole role,
        String location) {

    public static PublicUserDto from(User user) {
        return new PublicUserDto(
                user.getId(),
                user.getFullName(),
                user.getRole(),
                user.getLocation());
    }
}
