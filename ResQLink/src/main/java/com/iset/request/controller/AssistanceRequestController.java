package com.iset.request.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.request.dto.CreateAssistanceRequestDto;
import com.iset.request.dto.RequestAssignmentDto;
import com.iset.request.entity.AssistanceRequest;
import com.iset.request.enums.RequestCategory;
import com.iset.request.enums.RequestStatus;
import com.iset.request.security.AuthenticatedUser;
import com.iset.request.service.AssistanceRequestService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/requests")
public class AssistanceRequestController {

    private final AssistanceRequestService requestService;

    public AssistanceRequestController(AssistanceRequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<AssistanceRequest> createRequest(
            @Valid @RequestBody CreateAssistanceRequestDto dto,
            @AuthenticationPrincipal AuthenticatedUser caller) {

        AssistanceRequest createdRequest = requestService.createRequest(dto, caller);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(createdRequest);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AssistanceRequest> updateRequest(
            @PathVariable UUID id,
            @Valid @RequestBody CreateAssistanceRequestDto dto,
            @AuthenticationPrincipal AuthenticatedUser caller) {

        AssistanceRequest updatedRequest =
                requestService.updateRequest(id, dto, caller);

        return ResponseEntity.ok(updatedRequest);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAssociationRequest(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID associationId,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        requestService.deleteRequest(id, associationId, caller);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<AssistanceRequest> cancelRequest(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser caller) {

        AssistanceRequest cancelledRequest =
                requestService.cancelRequest(id, caller);

        return ResponseEntity.ok(cancelledRequest);
    }

    @PatchMapping("/{id}/moderate-remove")
    public ResponseEntity<AssistanceRequest> moderateRemoveRequest(
            @PathVariable UUID id) {
        return ResponseEntity.ok(requestService.moderateRemoveRequest(id));
    }

    @GetMapping
    public ResponseEntity<List<AssistanceRequest>> getAllRequests() {
        return ResponseEntity.ok(requestService.getAllRequests());
    }

    @GetMapping("/mine")
    public ResponseEntity<List<AssistanceRequest>> getMyRequests(
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(requestService.getMyRequests(caller));
    }

    @GetMapping("/association/{associationId}")
    public ResponseEntity<List<AssistanceRequest>> getRequestsByAssociation(
            @PathVariable UUID associationId,
            Authentication authentication) {
        requireAssociationReadAccess(associationId, authentication);
        return ResponseEntity.ok(
                requestService.getRequestsByAssociation(associationId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AssistanceRequest> getRequestById(
            @PathVariable UUID id) {
        return ResponseEntity.ok(requestService.getRequestById(id));
    }

    @GetMapping("/assignment/{id}")
    public ResponseEntity<RequestAssignmentDto> getRequestForAssignment(
            @PathVariable UUID id) {
        AssistanceRequest request = requestService.getRequestById(id);
        return ResponseEntity.ok(new RequestAssignmentDto(
                request.getId(),
                request.getAssociationId(),
                request.getBeneficiaryKey(),
                request.getTitle(),
                request.getStatus()));
    }

    @GetMapping("/available")
    public ResponseEntity<List<AssistanceRequest>> getAvailableRequests() {
        return ResponseEntity.ok(requestService.getAvailableRequests());
    }

    @GetMapping("/filter")
    public ResponseEntity<List<AssistanceRequest>> filterAvailableRequests(
            @RequestParam(required = false) RequestCategory category,
            @RequestParam(required = false) String location,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate preferredDate) {

        return ResponseEntity.ok(
                requestService.filterAvailableRequests(
                        category, location, preferredDate));
    }

    // Called by offer-service when a volunteer offer is accepted
    @PatchMapping("/{id}/assign")
    public ResponseEntity<AssistanceRequest> assignRequest(
            @PathVariable UUID id) {

        return ResponseEntity.ok(
                requestService.assignRequest(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AssistanceRequest> updateProgressStatus(
            @PathVariable UUID id,
            @RequestParam RequestStatus status) {
        return ResponseEntity.ok(
                requestService.updateProgressStatus(id, status));
    }

    private void requireAssociationReadAccess(
            UUID associationId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        boolean isInternalOrAdmin = authentication.getAuthorities().stream()
                .anyMatch(auth -> "ROLE_INTERNAL_SERVICE".equals(auth.getAuthority())
                        || "ROLE_ADMIN".equals(auth.getAuthority()));
        if (isInternalOrAdmin) {
            return;
        }
        if (authentication.getPrincipal() instanceof AuthenticatedUser user
                && user.isCoordinator()
                && user.associationId() != null
                && user.associationId().equals(associationId)) {
            return;
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You can only access requests belonging to your own association");
    }
}
