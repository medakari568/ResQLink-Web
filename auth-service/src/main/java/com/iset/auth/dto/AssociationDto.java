package com.iset.auth.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.iset.auth.entity.Association;
import com.iset.auth.entity.User;
import com.iset.auth.enums.VerificationStatus;

public record AssociationDto(
        UUID id,
        String name,
        String registrationNumber,
        String description,
        VerificationStatus verificationStatus,
        String verificationNote,
        UUID verifiedByUserId,
        LocalDateTime verifiedAt,
        LocalDateTime createdAt,
        UUID coordinatorId,
        String coordinatorName,
        String coordinatorEmail) {

    public static AssociationDto from(Association association, User coordinator) {
        return new AssociationDto(
                association.getId(),
                association.getName(),
                association.getRegistrationNumber(),
                association.getDescription(),
                association.getVerificationStatus(),
                association.getVerificationNote(),
                association.getVerifiedByUserId(),
                association.getVerifiedAt(),
                association.getCreatedAt(),
                coordinator == null ? null : coordinator.getId(),
                coordinator == null ? null : coordinator.getFullName(),
                coordinator == null ? null : coordinator.getEmail());
    }
}
