package com.iset.auth.config;

import java.time.LocalDateTime;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.iset.auth.entity.Association;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.UserRole;
import com.iset.auth.enums.VerificationStatus;
import com.iset.auth.repository.AssociationRepository;
import com.iset.auth.repository.UserRepository;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final AssociationRepository associationRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UserRepository userRepository,
            AssociationRepository associationRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.associationRepository = associationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User admin = seedUserIfMissing(
                "admin@resqlink.tn",
                "ResQLink Admin",
                "Admin123!",
                UserRole.ADMIN,
                "Tunis, Tunisia",
                null);

        seedUserIfMissing(
                "beneficiary@resqlink.tn",
                "Amina Ben Salah",
                "User123!",
                UserRole.BENEFICIARY,
                "Sfax, Tunisia",
                null);

        seedUserIfMissing(
                "volunteer@resqlink.tn",
                "Youssef Trabelsi",
                "User123!",
                UserRole.VOLUNTEER,
                "Sousse, Tunisia",
                null);

        Association approvedAssociation = seedAssociationIfMissing(
                "Croissant Rouge Local",
                "TN-ASSOC-2026-001",
                "Verified local humanitarian association coordinating emergency relief.",
                VerificationStatus.APPROVED,
                "Verified official registration",
                admin.getId());

        seedUserIfMissing(
                "coordinator@resqlink.tn",
                "Salma Gharbi",
                "User123!",
                UserRole.COORDINATOR,
                "Tunis, Tunisia",
                approvedAssociation);

        Association pendingAssociation = seedAssociationIfMissing(
                "Espoir Solidaire",
                "TN-ASSOC-2026-002",
                "Community solidarity association awaiting admin verification.",
                VerificationStatus.PENDING,
                null,
                null);

        seedUserIfMissing(
                "pending.coord@resqlink.tn",
                "Karim Mansouri",
                "User123!",
                UserRole.COORDINATOR,
                "Ariana, Tunisia",
                pendingAssociation);
    }

    private Association seedAssociationIfMissing(
            String name,
            String registrationNumber,
            String description,
            VerificationStatus status,
            String note,
            java.util.UUID verifiedByUserId) {
        return associationRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> {
                    Association association = new Association();
                    association.setName(name);
                    association.setRegistrationNumber(registrationNumber);
                    association.setDescription(description);
                    association.setVerificationStatus(status);
                    association.setVerificationNote(note);
                    association.setVerifiedByUserId(verifiedByUserId);
                    if (status == VerificationStatus.APPROVED) {
                        association.setVerifiedAt(LocalDateTime.now());
                    }
                    return associationRepository.save(association);
                });
    }

    private User seedUserIfMissing(
            String email,
            String fullName,
            String rawPassword,
            UserRole role,
            String location,
            Association association) {
        return userRepository.findByEmail(email)
                .orElseGet(() -> {
                    User user = new User();
                    user.setEmail(email);
                    user.setFullName(fullName);
                    user.setPasswordHash(passwordEncoder.encode(rawPassword));
                    user.setRole(role);
                    user.setAccountStatus(AccountStatus.ACTIVE);
                    user.setLocation(location);
                    user.setAssociation(association);
                    return userRepository.save(user);
                });
    }
}
