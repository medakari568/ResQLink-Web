package com.iset.auth.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.AssociationDto;
import com.iset.auth.dto.ModerationReportDto;
import com.iset.auth.dto.ResolveReportRequest;
import com.iset.auth.dto.UpdateUserRoleRequest;
import com.iset.auth.dto.UpdateUserStatusRequest;
import com.iset.auth.dto.UserProfileDto;
import com.iset.auth.dto.VerifyAssociationRequest;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.ReportStatus;
import com.iset.auth.enums.UserRole;
import com.iset.auth.enums.VerificationStatus;
import com.iset.auth.security.AuthenticatedUser;
import com.iset.auth.service.AdminService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserProfileDto>> listUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(adminService.listUsers(role, status, search));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<UserProfileDto> updateUserStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return ResponseEntity.ok(
                adminService.updateUserStatus(id, request.getStatus(), requireAdminId(admin)));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> softDeleteUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        adminService.softDeleteUser(id, requireAdminId(admin));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<UserProfileDto> updateUserRole(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRoleRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return ResponseEntity.ok(
                adminService.updateUserRole(id, request.getRole(), requireAdminId(admin)));
    }

    @GetMapping("/associations")
    public ResponseEntity<List<AssociationDto>> listAssociations(
            @RequestParam(required = false) VerificationStatus status) {
        return ResponseEntity.ok(adminService.listAssociations(status));
    }

    @PatchMapping("/associations/{id}/verify")
    public ResponseEntity<AssociationDto> verifyAssociation(
            @PathVariable UUID id,
            @Valid @RequestBody VerifyAssociationRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return ResponseEntity.ok(
                adminService.verifyAssociation(id, request, requireAdminId(admin)));
    }

    @GetMapping("/reports")
    public ResponseEntity<List<ModerationReportDto>> listReports(
            @RequestParam(required = false) ReportStatus status) {
        return ResponseEntity.ok(adminService.listReports(status));
    }

    @PatchMapping("/reports/{id}/resolve")
    public ResponseEntity<ModerationReportDto> resolveReport(
            @PathVariable UUID id,
            @Valid @RequestBody ResolveReportRequest request,
            @AuthenticationPrincipal AuthenticatedUser admin,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
            String authorizationHeader) {
        return ResponseEntity.ok(adminService.resolveReport(
                id, request, requireAdminId(admin), authorizationHeader));
    }

    private UUID requireAdminId(AuthenticatedUser admin) {
        if (admin == null || admin.userId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return admin.userId();
    }
}
