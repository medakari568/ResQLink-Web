package com.iset.auth.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.iset.auth.entity.Association;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.UserRole;
import com.iset.auth.enums.VerificationStatus;

public record UserProfileDto(
        UUID id,
        String fullName,
        String email,
        String phone,
        String location,
        String bio,
        UserRole role,
        AccountStatus accountStatus,
        UUID associationId,
        String associationName,
        VerificationStatus associationVerificationStatus,
        LocalDateTime createdAt) {

    public static UserProfileDto from(User user) {
        Association association = user.getAssociation();
        return new UserProfileDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getLocation(),
                user.getBio(),
                user.getRole(),
                user.getAccountStatus(),
                association == null ? null : association.getId(),
                association == null ? null : association.getName(),
                association == null ? null : association.getVerificationStatus(),
                user.getCreatedAt());
    }
}
