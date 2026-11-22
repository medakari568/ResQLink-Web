package com.iset.request.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String email,
        String fullName,
        String role,
        String status,
        UUID associationId,
        String associationName,
        boolean associationVerified) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isCoordinator() {
        return "COORDINATOR".equals(role);
    }

    public boolean isBeneficiary() {
        return "BENEFICIARY".equals(role);
    }

    public boolean isVolunteer() {
        return "VOLUNTEER".equals(role);
    }
}
