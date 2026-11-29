package com.iset.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.AuthResponse;
import com.iset.auth.dto.CreateReportRequest;
import com.iset.auth.dto.ForgotPasswordRequest;
import com.iset.auth.dto.LoginRequest;
import com.iset.auth.dto.ModerationReportDto;
import com.iset.auth.dto.RefreshTokenRequest;
import com.iset.auth.dto.RegisterRequest;
import com.iset.auth.dto.ResetPasswordRequest;
import com.iset.auth.dto.ResolveReportRequest;
import com.iset.auth.dto.UpdateProfileRequest;
import com.iset.auth.dto.VerifyAssociationRequest;
import com.iset.auth.entity.Association;
import com.iset.auth.entity.ModerationReport;
import com.iset.auth.entity.PasswordResetToken;
import com.iset.auth.entity.RefreshToken;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.ModerationAction;
import com.iset.auth.enums.ReportReason;
import com.iset.auth.enums.ReportStatus;
import com.iset.auth.enums.ReportTargetType;
import com.iset.auth.enums.UserRole;
import com.iset.auth.enums.VerificationStatus;
import com.iset.auth.repository.AssociationRepository;
import com.iset.auth.repository.ModerationReportRepository;
import com.iset.auth.repository.PasswordResetTokenRepository;
import com.iset.auth.repository.RefreshTokenRepository;
import com.iset.auth.repository.UserRepository;
import com.iset.auth.security.AuthenticatedUser;
import com.iset.auth.security.JwtService;

class AuthSprint3ServiceTests {

    private static final String TEST_SECRET = "ResQLinkSprint3SuperSecretJwtKeyForHs256Signing2026!";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService(TEST_SECRET, 86400L);

    @Test
    void registerCreatesCoordinatorWithPendingAssociationAndJwtClaims() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
        RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        when(refreshTokens.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        UUID associationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(users.existsByEmail("coord@test.tn")).thenReturn(false);
        when(associations.save(any(Association.class))).thenAnswer(inv -> {
            Association a = inv.getArgument(0);
            a.setId(associationId);
            a.setCreatedAt(LocalDateTime.now());
            return a;
        });
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(userId);
            u.setCreatedAt(LocalDateTime.now());
            return u;
        });

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Salma Gharbi");
        request.setEmail("  COORD@Test.tn ");
        request.setPassword("Secret123!");
        request.setRole(UserRole.COORDINATOR);
        request.setAssociationName("Croissant Rouge Local");
        request.setRegistrationNumber("TN-2026-01");

        AuthService service = new AuthService(users, associations, tokens, refreshTokens, passwordEncoder, jwtService);
        AuthResponse response = service.register(request);

        assertEquals("Bearer", response.tokenType());
        assertEquals(86400L, response.expiresInSeconds());
        assertNotNull(response.refreshToken());
        assertEquals(604800L, response.refreshExpiresInSeconds());
        assertEquals("coord@test.tn", response.user().email());
        assertEquals(VerificationStatus.PENDING, response.user().associationVerificationStatus());
        assertEquals(associationId, response.user().associationId());

        AuthenticatedUser parsed = jwtService.parseToken(response.token());
        assertEquals(userId, parsed.userId());
        assertEquals("COORDINATOR", parsed.role());
        assertEquals("ACTIVE", parsed.status());
        assertEquals(associationId, parsed.associationId());
        assertEquals("Croissant Rouge Local", parsed.associationName());
        assertFalse(parsed.associationVerified());
    }

    @Test
    void registerRejectsAdminRoleDuplicateEmailAndMissingCoordinatorAssociation() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
        AuthService service = new AuthService(users, associations, tokens, passwordEncoder, jwtService);

        RegisterRequest adminRequest = new RegisterRequest();
        adminRequest.setFullName("Hacker");
        adminRequest.setEmail("hacker@test.tn");
        adminRequest.setPassword("Secret123!");
        adminRequest.setRole(UserRole.ADMIN);

        ResponseStatusException adminError = assertThrows(
                ResponseStatusException.class, () -> service.register(adminRequest));
        assertEquals(403, adminError.getStatusCode().value());

        when(users.existsByEmail("dup@test.tn")).thenReturn(true);
        RegisterRequest duplicate = new RegisterRequest();
        duplicate.setFullName("Dup");
        duplicate.setEmail("dup@test.tn");
        duplicate.setPassword("Secret123!");
        duplicate.setRole(UserRole.BENEFICIARY);

        ResponseStatusException dupError = assertThrows(
                ResponseStatusException.class, () -> service.register(duplicate));
        assertEquals(409, dupError.getStatusCode().value());

        when(users.existsByEmail("coord2@test.tn")).thenReturn(false);
        RegisterRequest coordMissingAssoc = new RegisterRequest();
        coordMissingAssoc.setFullName("Coord");
        coordMissingAssoc.setEmail("coord2@test.tn");
        coordMissingAssoc.setPassword("Secret123!");
        coordMissingAssoc.setRole(UserRole.COORDINATOR);
        coordMissingAssoc.setAssociationName("   ");

        ResponseStatusException coordError = assertThrows(
                ResponseStatusException.class, () -> service.register(coordMissingAssoc));
        assertEquals(400, coordError.getStatusCode().value());
    }

    @Test
    void loginRejectsBadPasswordAndSuspendedOrDeletedUsers() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
        RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        when(refreshTokens.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        AuthService service = new AuthService(users, associations, tokens, refreshTokens, passwordEncoder, jwtService);

        User activeUser = buildUser(UserRole.VOLUNTEER, AccountStatus.ACTIVE);
        when(users.findByEmail("user@test.tn")).thenReturn(Optional.of(activeUser));

        LoginRequest badPass = new LoginRequest();
        badPass.setEmail("user@test.tn");
        badPass.setPassword("WrongPass!");
        ResponseStatusException unauthorized = assertThrows(
                ResponseStatusException.class, () -> service.login(badPass));
        assertEquals(401, unauthorized.getStatusCode().value());

        LoginRequest validLogin = new LoginRequest();
        validLogin.setEmail("USER@test.tn");
        validLogin.setPassword("Password123!");
        AuthResponse ok = service.login(validLogin);
        assertEquals(activeUser.getId(), ok.user().id());
        assertNotNull(ok.refreshToken());
        assertEquals(604800L, ok.refreshExpiresInSeconds());

        activeUser.setAccountStatus(AccountStatus.SUSPENDED);
        ResponseStatusException suspended = assertThrows(
                ResponseStatusException.class, () -> service.login(validLogin));
        assertEquals(403, suspended.getStatusCode().value());

        activeUser.setAccountStatus(AccountStatus.DELETED);
        ResponseStatusException deleted = assertThrows(
                ResponseStatusException.class, () -> service.login(validLogin));
        assertEquals(403, deleted.getStatusCode().value());
    }

    @Test
    void refreshRotatesValidTokenRejectsInvalidRevokedExpiredAndInactiveAndLogoutRevokes() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
        RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        when(refreshTokens.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        AuthService service = new AuthService(users, associations, tokens, refreshTokens, passwordEncoder, jwtService);

        User activeUser = buildUser(UserRole.BENEFICIARY, AccountStatus.ACTIVE);
        RefreshToken valid = new RefreshToken();
        valid.setId(UUID.randomUUID());
        valid.setToken("valid-rt");
        valid.setUser(activeUser);
        valid.setExpiresAt(LocalDateTime.now().plusDays(7));
        valid.setRevoked(false);

        when(refreshTokens.findByToken("valid-rt")).thenReturn(Optional.of(valid));
        when(refreshTokens.findByToken("missing-rt")).thenReturn(Optional.empty());

        AuthResponse refreshed = service.refresh(new RefreshTokenRequest("valid-rt"));
        assertTrue(valid.isRevoked());
        assertNotNull(refreshed.token());
        assertNotNull(refreshed.refreshToken());
        assertEquals(604800L, refreshed.refreshExpiresInSeconds());

        // Reusing rotated (now revoked) token returns 401
        ResponseStatusException revokedErr = assertThrows(
                ResponseStatusException.class, () -> service.refresh(new RefreshTokenRequest("valid-rt")));
        assertEquals(401, revokedErr.getStatusCode().value());

        // Missing token returns 401
        ResponseStatusException missingErr = assertThrows(
                ResponseStatusException.class, () -> service.refresh(new RefreshTokenRequest("missing-rt")));
        assertEquals(401, missingErr.getStatusCode().value());

        // Expired token returns 401
        RefreshToken expired = new RefreshToken();
        expired.setToken("expired-rt");
        expired.setUser(activeUser);
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        expired.setRevoked(false);
        when(refreshTokens.findByToken("expired-rt")).thenReturn(Optional.of(expired));
        ResponseStatusException expiredErr = assertThrows(
                ResponseStatusException.class, () -> service.refresh(new RefreshTokenRequest("expired-rt")));
        assertEquals(401, expiredErr.getStatusCode().value());

        // Suspended user returns 403
        User suspendedUser = buildUser(UserRole.VOLUNTEER, AccountStatus.SUSPENDED);
        RefreshToken suspendedToken = new RefreshToken();
        suspendedToken.setToken("suspended-rt");
        suspendedToken.setUser(suspendedUser);
        suspendedToken.setExpiresAt(LocalDateTime.now().plusDays(1));
        suspendedToken.setRevoked(false);
        when(refreshTokens.findByToken("suspended-rt")).thenReturn(Optional.of(suspendedToken));
        ResponseStatusException forbiddenErr = assertThrows(
                ResponseStatusException.class, () -> service.refresh(new RefreshTokenRequest("suspended-rt")));
        assertEquals(403, forbiddenErr.getStatusCode().value());

        // Logout revokes token best-effort and ignores unknown tokens
        RefreshToken activeRt = new RefreshToken();
        activeRt.setToken("logout-rt");
        activeRt.setUser(activeUser);
        activeRt.setExpiresAt(LocalDateTime.now().plusDays(7));
        activeRt.setRevoked(false);
        when(refreshTokens.findByToken("logout-rt")).thenReturn(Optional.of(activeRt));

        service.logout(new RefreshTokenRequest("logout-rt"));
        assertTrue(activeRt.isRevoked());
        service.logout(new RefreshTokenRequest("missing-rt"));
    }

    @Test
    void forgotAndResetPasswordFlowUpdatesHashAndPreventsReuseOrExpiredTokens() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
        AuthService service = new AuthService(users, associations, tokens, passwordEncoder, jwtService);

        User user = buildUser(UserRole.BENEFICIARY, AccountStatus.ACTIVE);
        when(users.findByEmail("user@test.tn")).thenReturn(Optional.of(user));
        when(tokens.save(any(PasswordResetToken.class))).thenAnswer(inv -> inv.getArgument(0));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        ForgotPasswordRequest forgot = new ForgotPasswordRequest();
        forgot.setEmail("user@test.tn");
        var forgotRes = service.forgotPassword(forgot);
        assertNotNull(forgotRes.resetToken());
        assertTrue(forgotRes.expiresAt().isAfter(LocalDateTime.now().plusMinutes(25)));

        PasswordResetToken savedToken = new PasswordResetToken();
        savedToken.setToken(forgotRes.resetToken());
        savedToken.setUser(user);
        savedToken.setExpiresAt(forgotRes.expiresAt());
        savedToken.setUsed(false);

        when(tokens.findByToken(forgotRes.resetToken())).thenReturn(Optional.of(savedToken));

        ResetPasswordRequest reset = new ResetPasswordRequest();
        reset.setToken(forgotRes.resetToken());
        reset.setNewPassword("NewSecure456!");
        service.resetPassword(reset);

        assertTrue(savedToken.isUsed());
        assertTrue(passwordEncoder.matches("NewSecure456!", user.getPasswordHash()));

        ResponseStatusException reuseError = assertThrows(
                ResponseStatusException.class, () -> service.resetPassword(reset));
        assertEquals(400, reuseError.getStatusCode().value());

        PasswordResetToken expiredToken = new PasswordResetToken();
        expiredToken.setToken("expired-token");
        expiredToken.setUser(user);
        expiredToken.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        expiredToken.setUsed(false);
        when(tokens.findByToken("expired-token")).thenReturn(Optional.of(expiredToken));

        ResetPasswordRequest expiredReset = new ResetPasswordRequest();
        expiredReset.setToken("expired-token");
        expiredReset.setNewPassword("Another789!");
        ResponseStatusException expiredError = assertThrows(
                ResponseStatusException.class, () -> service.resetPassword(expiredReset));
        assertEquals(400, expiredError.getStatusCode().value());
    }

    @Test
    void updateProfileValidatesCurrentPasswordAndReissuesJwt() {
        UserRepository users = mock(UserRepository.class);
        UserService userService = new UserService(users, passwordEncoder, jwtService);

        User user = buildUser(UserRole.BENEFICIARY, AccountStatus.ACTIVE);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest wrongCurrent = new UpdateProfileRequest();
        wrongCurrent.setFullName("Updated Name");
        wrongCurrent.setCurrentPassword("WrongPassword!");
        wrongCurrent.setNewPassword("BrandNew123!");

        ResponseStatusException badCurrent = assertThrows(
                ResponseStatusException.class,
                () -> userService.updateMyProfile(user.getId(), wrongCurrent));
        assertEquals(400, badCurrent.getStatusCode().value());

        UpdateProfileRequest validUpdate = new UpdateProfileRequest();
        validUpdate.setFullName("Amina Updated");
        validUpdate.setLocation("Nabeul");
        validUpdate.setBio("Community helper");
        validUpdate.setCurrentPassword("Password123!");
        validUpdate.setNewPassword("UpdatedPass99!");

        AuthResponse updated = userService.updateMyProfile(user.getId(), validUpdate);
        assertEquals("Amina Updated", updated.user().fullName());
        assertTrue(passwordEncoder.matches("UpdatedPass99!", user.getPasswordHash()));

        AuthenticatedUser claims = jwtService.parseToken(updated.token());
        assertEquals("Amina Updated", claims.fullName());
    }

    @Test
    void adminUserManagementSupportsFilteringStatusRoleAndBlocksSelfModification() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        ModerationReportRepository reports = mock(ModerationReportRepository.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        AdminService adminService = new AdminService(
                users, associations, reports, restTemplate,
                "http://localhost:8080", "internal-key");

        UUID adminId = UUID.randomUUID();
        User admin = buildUser(UserRole.ADMIN, AccountStatus.ACTIVE);
        admin.setId(adminId);
        admin.setEmail("admin@resqlink.tn");

        User volunteer = buildUser(UserRole.VOLUNTEER, AccountStatus.ACTIVE);
        volunteer.setFullName("Youssef Trabelsi");
        volunteer.setEmail("youssef@resqlink.tn");

        when(users.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(admin, volunteer));
        when(users.findById(volunteer.getId())).thenReturn(Optional.of(volunteer));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var filtered = adminService.listUsers(UserRole.VOLUNTEER, AccountStatus.ACTIVE, "youssef");
        assertEquals(1, filtered.size());
        assertEquals(volunteer.getId(), filtered.get(0).id());

        ResponseStatusException selfSuspend = assertThrows(
                ResponseStatusException.class,
                () -> adminService.updateUserStatus(adminId, AccountStatus.SUSPENDED, adminId));
        assertEquals(400, selfSuspend.getStatusCode().value());

        ResponseStatusException selfDelete = assertThrows(
                ResponseStatusException.class,
                () -> adminService.softDeleteUser(adminId, adminId));
        assertEquals(400, selfDelete.getStatusCode().value());

        ResponseStatusException selfDemote = assertThrows(
                ResponseStatusException.class,
                () -> adminService.updateUserRole(adminId, UserRole.BENEFICIARY, adminId));
        assertEquals(400, selfDemote.getStatusCode().value());

        var promoted = adminService.updateUserRole(volunteer.getId(), UserRole.COORDINATOR, adminId);
        assertEquals(UserRole.COORDINATOR, promoted.role());

        adminService.softDeleteUser(volunteer.getId(), adminId);
        assertEquals(AccountStatus.DELETED, volunteer.getAccountStatus());
    }

    @Test
    void adminVerifyAssociationUpdatesStatusAndRejectsPendingDecision() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        ModerationReportRepository reports = mock(ModerationReportRepository.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        AdminService adminService = new AdminService(
                users, associations, reports, restTemplate,
                "http://localhost:8080", "internal-key");

        UUID adminId = UUID.randomUUID();
        UUID assocId = UUID.randomUUID();
        Association association = new Association();
        association.setId(assocId);
        association.setName("Espoir Solidaire");
        association.setVerificationStatus(VerificationStatus.PENDING);

        User coordinator = buildUser(UserRole.COORDINATOR, AccountStatus.ACTIVE);
        coordinator.setAssociation(association);

        when(associations.findById(assocId)).thenReturn(Optional.of(association));
        when(associations.save(any(Association.class))).thenAnswer(inv -> inv.getArgument(0));
        when(users.findFirstByAssociationIdOrderByCreatedAtAsc(assocId))
                .thenReturn(Optional.of(coordinator));

        VerifyAssociationRequest invalid = new VerifyAssociationRequest();
        invalid.setDecision(VerificationStatus.PENDING);
        ResponseStatusException pendingErr = assertThrows(
                ResponseStatusException.class,
                () -> adminService.verifyAssociation(assocId, invalid, adminId));
        assertEquals(400, pendingErr.getStatusCode().value());

        VerifyAssociationRequest approve = new VerifyAssociationRequest();
        approve.setDecision(VerificationStatus.APPROVED);
        approve.setNote("Documents verified");

        var dto = adminService.verifyAssociation(assocId, approve, adminId);
        assertEquals(VerificationStatus.APPROVED, dto.verificationStatus());
        assertEquals("Documents verified", dto.verificationNote());
        assertEquals(adminId, dto.verifiedByUserId());
        assertNotNull(dto.verifiedAt());
        assertEquals(coordinator.getEmail(), dto.coordinatorEmail());
    }

    @Test
    void reportCreationPreventsSelfReportAndDuplicateOpenReports() {
        ModerationReportRepository reports = mock(ModerationReportRepository.class);
        UserRepository users = mock(UserRepository.class);
        ReportService reportService = new ReportService(reports, users);

        User reporter = buildUser(UserRole.BENEFICIARY, AccountStatus.ACTIVE);
        when(users.findById(reporter.getId())).thenReturn(Optional.of(reporter));
        when(reports.save(any(ModerationReport.class))).thenAnswer(inv -> {
            ModerationReport r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            r.setCreatedAt(LocalDateTime.now());
            return r;
        });

        CreateReportRequest selfReport = new CreateReportRequest();
        selfReport.setTargetType(ReportTargetType.USER);
        selfReport.setTargetId(reporter.getId());
        selfReport.setReason(ReportReason.HARASSMENT);
        selfReport.setDetails("Self report attempt");

        ResponseStatusException selfErr = assertThrows(
                ResponseStatusException.class,
                () -> reportService.createReport(reporter.getId(), selfReport));
        assertEquals(400, selfErr.getStatusCode().value());

        UUID requestId = UUID.randomUUID();
        CreateReportRequest validReport = new CreateReportRequest();
        validReport.setTargetType(ReportTargetType.REQUEST);
        validReport.setTargetId(requestId);
        validReport.setReason(ReportReason.SPAM);
        validReport.setDetails("Repeated spam request");

        when(reports.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
                reporter.getId(), ReportTargetType.REQUEST, requestId, ReportStatus.OPEN))
                .thenReturn(false)
                .thenReturn(true);

        ModerationReportDto created = reportService.createReport(reporter.getId(), validReport);
        assertEquals(ReportStatus.OPEN, created.status());
        assertEquals(ModerationAction.NONE, created.actionTaken());

        ResponseStatusException dupErr = assertThrows(
                ResponseStatusException.class,
                () -> reportService.createReport(reporter.getId(), validReport));
        assertEquals(409, dupErr.getStatusCode().value());
    }

    @Test
    void adminResolveReportHandlesDismissalUserSuspensionAndRequestRemoval() {
        UserRepository users = mock(UserRepository.class);
        AssociationRepository associations = mock(AssociationRepository.class);
        ModerationReportRepository reports = mock(ModerationReportRepository.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        AdminService adminService = new AdminService(
                users, associations, reports, restTemplate,
                "http://localhost:8080", "resqlink-internal-dev-key");

        UUID adminId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        UUID targetRequestId = UUID.randomUUID();

        User targetUser = buildUser(UserRole.VOLUNTEER, AccountStatus.ACTIVE);
        targetUser.setId(targetUserId);

        ModerationReport userReport = new ModerationReport();
        userReport.setId(UUID.randomUUID());
        userReport.setTargetType(ReportTargetType.USER);
        userReport.setTargetId(targetUserId);
        userReport.setStatus(ReportStatus.OPEN);

        ModerationReport requestReport = new ModerationReport();
        requestReport.setId(UUID.randomUUID());
        requestReport.setTargetType(ReportTargetType.REQUEST);
        requestReport.setTargetId(targetRequestId);
        requestReport.setStatus(ReportStatus.OPEN);

        when(reports.findById(userReport.getId())).thenReturn(Optional.of(userReport));
        when(reports.findById(requestReport.getId())).thenReturn(Optional.of(requestReport));
        when(reports.save(any(ModerationReport.class))).thenAnswer(inv -> inv.getArgument(0));
        when(users.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveReportRequest invalidDismiss = new ResolveReportRequest();
        invalidDismiss.setResolution(ReportStatus.DISMISSED);
        invalidDismiss.setAction(ModerationAction.WARNING_ISSUED);
        ResponseStatusException dismissErr = assertThrows(
                ResponseStatusException.class,
                () -> adminService.resolveReport(userReport.getId(), invalidDismiss, adminId, "Bearer abc"));
        assertEquals(400, dismissErr.getStatusCode().value());

        ResolveReportRequest suspendResolution = new ResolveReportRequest();
        suspendResolution.setResolution(ReportStatus.ACTION_TAKEN);
        suspendResolution.setAction(ModerationAction.USER_SUSPENDED);
        suspendResolution.setAdminNote("Confirmed abuse");

        ModerationReportDto suspendedDto = adminService.resolveReport(
                userReport.getId(), suspendResolution, adminId, "Bearer abc");
        assertEquals(ReportStatus.ACTION_TAKEN, suspendedDto.status());
        assertEquals(AccountStatus.SUSPENDED, targetUser.getAccountStatus());

        when(restTemplate.exchange(
                eq("http://localhost:8080/api/requests/" + targetRequestId + "/moderate-remove"),
                eq(HttpMethod.PATCH),
                any(HttpEntity.class),
                eq(Object.class)))
                .thenReturn(ResponseEntity.ok().build());

        ResolveReportRequest removeRequestResolution = new ResolveReportRequest();
        removeRequestResolution.setResolution(ReportStatus.ACTION_TAKEN);
        removeRequestResolution.setAction(ModerationAction.REQUEST_REMOVED);
        removeRequestResolution.setAdminNote("Fraudulent request removed");

        ModerationReportDto removedDto = adminService.resolveReport(
                requestReport.getId(), removeRequestResolution, adminId, "Bearer admin-jwt");
        assertEquals(ModerationAction.REQUEST_REMOVED, removedDto.actionTaken());

        ArgumentCaptor<HttpEntity<?>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(
                eq("http://localhost:8080/api/requests/" + targetRequestId + "/moderate-remove"),
                eq(HttpMethod.PATCH),
                entityCaptor.capture(),
                eq(Object.class));
        assertEquals("Bearer admin-jwt", entityCaptor.getValue().getHeaders().getFirst("Authorization"));
        assertEquals("resqlink-internal-dev-key",
                entityCaptor.getValue().getHeaders().getFirst("X-Internal-Service-Key"));
    }

    @Test
    void jwtServiceValidatesClaimsAndRejectsTamperedUnsupportedAndExpiredTokens() {
        User user = buildUser(UserRole.BENEFICIARY, AccountStatus.ACTIVE);
        String token = jwtService.generateToken(user);

        AuthenticatedUser parsed = jwtService.parseToken(token);
        assertEquals(user.getId(), parsed.userId());
        assertEquals(user.getEmail(), parsed.email());
        assertEquals("BENEFICIARY", parsed.role());
        assertNull(parsed.associationId());
        assertFalse(parsed.associationVerified());

        String[] parts = token.split("\\.");
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                        .replace("BENEFICIARY", "ADMIN")
                        .getBytes(StandardCharsets.UTF_8));
        String tamperedToken = parts[0] + "." + tamperedPayload + "." + parts[2];
        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tamperedToken));

        String algNoneHeader = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.parseToken(algNoneHeader + "." + parts[1] + "." + parts[2]));

        JwtService expiredJwtService = new JwtService(TEST_SECRET, -10L);
        String expiredToken = expiredJwtService.generateToken(user);
        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(expiredToken));
    }

    private User buildUser(UserRole role, AccountStatus status) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFullName("Test User");
        user.setEmail("user@test.tn");
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setAccountStatus(status);
        user.setCreatedAt(LocalDateTime.now());
        return user;
    }
}
