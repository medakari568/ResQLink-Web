package com.iset.auth.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.AssociationDto;
import com.iset.auth.dto.ModerationReportDto;
import com.iset.auth.dto.ResolveReportRequest;
import com.iset.auth.dto.UserProfileDto;
import com.iset.auth.dto.VerifyAssociationRequest;
import com.iset.auth.entity.Association;
import com.iset.auth.entity.ModerationReport;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.ModerationAction;
import com.iset.auth.enums.ReportStatus;
import com.iset.auth.enums.ReportTargetType;
import com.iset.auth.enums.UserRole;
import com.iset.auth.enums.VerificationStatus;
import com.iset.auth.repository.AssociationRepository;
import com.iset.auth.repository.ModerationReportRepository;
import com.iset.auth.repository.UserRepository;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final AssociationRepository associationRepository;
    private final ModerationReportRepository reportRepository;
    private final RestTemplate restTemplate;
    private final String requestServiceUrl;
    private final String internalServiceKey;

    public AdminService(
            UserRepository userRepository,
            AssociationRepository associationRepository,
            ModerationReportRepository reportRepository,
            RestTemplate restTemplate,
            @Value("${resqlink.request-service.url:http://localhost:8080}")
            String requestServiceUrl,
            @Value("${resqlink.internal.service-key:resqlink-internal-dev-key}")
            String internalServiceKey) {
        this.userRepository = userRepository;
        this.associationRepository = associationRepository;
        this.reportRepository = reportRepository;
        this.restTemplate = restTemplate;
        this.requestServiceUrl = requestServiceUrl;
        this.internalServiceKey = internalServiceKey;
    }

    @Transactional(readOnly = true)
    public List<UserProfileDto> listUsers(UserRole role, AccountStatus status, String search) {
        String query = search == null || search.isBlank()
                ? null
                : search.trim().toLowerCase(Locale.ROOT);
        return userRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(user -> role == null || user.getRole() == role)
                .filter(user -> status == null || user.getAccountStatus() == status)
                .filter(user -> query == null || matchesSearch(user, query))
                .map(UserProfileDto::from)
                .toList();
    }

    @Transactional
    public UserProfileDto updateUserStatus(UUID targetUserId, AccountStatus status, UUID adminId) {
        if (targetUserId.equals(adminId) && status != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Administrator cannot suspend or delete their own account");
        }
        User user = findUserOrThrow(targetUserId);
        user.setAccountStatus(status);
        return UserProfileDto.from(userRepository.save(user));
    }

    @Transactional
    public void softDeleteUser(UUID targetUserId, UUID adminId) {
        if (targetUserId.equals(adminId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Administrator cannot delete their own account");
        }
        User user = findUserOrThrow(targetUserId);
        user.setAccountStatus(AccountStatus.DELETED);
        userRepository.save(user);
    }

    @Transactional
    public UserProfileDto updateUserRole(UUID targetUserId, UserRole role, UUID adminId) {
        if (targetUserId.equals(adminId) && role != UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Administrator cannot remove their own ADMIN role");
        }
        User user = findUserOrThrow(targetUserId);
        user.setRole(role);
        return UserProfileDto.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<AssociationDto> listAssociations(VerificationStatus status) {
        List<Association> associations = status == null
                ? associationRepository.findAllByOrderByCreatedAtDesc()
                : associationRepository.findByVerificationStatusOrderByCreatedAtDesc(status);
        return associations.stream()
                .map(association -> AssociationDto.from(
                        association,
                        findCoordinator(association.getId())))
                .toList();
    }

    @Transactional
    public AssociationDto verifyAssociation(
            UUID associationId,
            VerifyAssociationRequest request,
            UUID adminId) {
        if (request.getDecision() != VerificationStatus.APPROVED
                && request.getDecision() != VerificationStatus.REJECTED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Verification decision must be APPROVED or REJECTED");
        }

        Association association = associationRepository.findById(associationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Association not found"));

        association.setVerificationStatus(request.getDecision());
        association.setVerificationNote(trimToNull(request.getNote()));
        association.setVerifiedByUserId(adminId);
        association.setVerifiedAt(LocalDateTime.now());

        Association saved = associationRepository.save(association);
        return AssociationDto.from(saved, findCoordinator(associationId));
    }

    @Transactional(readOnly = true)
    public List<ModerationReportDto> listReports(ReportStatus status) {
        List<ModerationReport> reports = status == null
                ? reportRepository.findAllByOrderByCreatedAtDesc()
                : reportRepository.findByStatusOrderByCreatedAtDesc(status);
        return reports.stream()
                .map(ModerationReportDto::from)
                .toList();
    }

    @Transactional
    public ModerationReportDto resolveReport(
            UUID reportId,
            ResolveReportRequest request,
            UUID adminId,
            String bearerAuthorizationHeader) {
        ModerationReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Moderation report not found"));

        if (report.getStatus() == ReportStatus.ACTION_TAKEN
                || report.getStatus() == ReportStatus.DISMISSED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Moderation report has already been resolved");
        }

        if (request.getResolution() != ReportStatus.ACTION_TAKEN
                && request.getResolution() != ReportStatus.DISMISSED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Resolution must be ACTION_TAKEN or DISMISSED");
        }

        if (request.getResolution() == ReportStatus.DISMISSED
                && request.getAction() != ModerationAction.NONE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dismissed reports must have action NONE");
        }

        applyModerationAction(report, request.getAction(), adminId, bearerAuthorizationHeader);

        report.setStatus(request.getResolution());
        report.setActionTaken(request.getAction());
        report.setAdminNote(trimToNull(request.getAdminNote()));
        report.setResolvedByAdminId(adminId);
        report.setResolvedAt(LocalDateTime.now());

        return ModerationReportDto.from(reportRepository.save(report));
    }

    private void applyModerationAction(
            ModerationReport report,
            ModerationAction action,
            UUID adminId,
            String bearerAuthorizationHeader) {
        if (action == ModerationAction.USER_SUSPENDED) {
            if (report.getTargetType() != ReportTargetType.USER) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "USER_SUSPENDED action only applies to USER reports");
            }
            if (report.getTargetId().equals(adminId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Administrator cannot suspend their own account");
            }
            User targetUser = findUserOrThrow(report.getTargetId());
            targetUser.setAccountStatus(AccountStatus.SUSPENDED);
            userRepository.save(targetUser);
        } else if (action == ModerationAction.REQUEST_REMOVED) {
            if (report.getTargetType() != ReportTargetType.REQUEST) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "REQUEST_REMOVED action only applies to REQUEST reports");
            }
            moderateRemoveRequest(report.getTargetId(), bearerAuthorizationHeader);
        }
    }

    private void moderateRemoveRequest(UUID requestId, String bearerAuthorizationHeader) {
        HttpHeaders headers = new HttpHeaders();
        if (bearerAuthorizationHeader != null && !bearerAuthorizationHeader.isBlank()) {
            headers.set("Authorization", bearerAuthorizationHeader);
        }
        headers.set("X-Internal-Service-Key", internalServiceKey);

        try {
            restTemplate.exchange(
                    requestServiceUrl + "/api/requests/" + requestId + "/moderate-remove",
                    HttpMethod.PATCH,
                    new HttpEntity<>(headers),
                    Object.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Target request not found", ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Failed to remove target request via request-service",
                    ex);
        }
    }

    private User findUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private User findCoordinator(UUID associationId) {
        return userRepository.findFirstByAssociationIdOrderByCreatedAtAsc(associationId)
                .orElse(null);
    }

    private boolean matchesSearch(User user, String query) {
        if (containsIgnoreCase(user.getFullName(), query)
                || containsIgnoreCase(user.getEmail(), query)
                || containsIgnoreCase(user.getLocation(), query)) {
            return true;
        }
        return user.getAssociation() != null
                && containsIgnoreCase(user.getAssociation().getName(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
