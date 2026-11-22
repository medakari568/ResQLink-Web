package com.iset.request.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.iset.request.dto.CreateAssistanceRequestDto;
import com.iset.request.dto.RequestAssignmentDto;
import com.iset.request.entity.AssistanceRequest;
import com.iset.request.service.AssistanceRequestService;

import jakarta.validation.Valid;
import java.util.List;
import com.iset.request.enums.RequestCategory;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/requests")
public class AssistanceRequestController {

    private final AssistanceRequestService requestService;

    public AssistanceRequestController(AssistanceRequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<AssistanceRequest> createRequest(
            @Valid @RequestBody CreateAssistanceRequestDto dto) {

        AssistanceRequest createdRequest = requestService.createRequest(dto);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(createdRequest);
    }
    @PutMapping("/{id}")
    public ResponseEntity<AssistanceRequest> updateRequest(
            @PathVariable UUID id,
            @Valid @RequestBody CreateAssistanceRequestDto dto) {

        AssistanceRequest updatedRequest =
                requestService.updateRequest(id, dto);

        return ResponseEntity.ok(updatedRequest);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAssociationRequest(
            @PathVariable UUID id,
            @RequestParam UUID associationId) {
        requestService.deleteAssociationRequest(id, associationId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<AssistanceRequest> cancelRequest(
            @PathVariable UUID id) {

        AssistanceRequest cancelledRequest =
                requestService.cancelRequest(id);

        return ResponseEntity.ok(cancelledRequest);
    }
    @GetMapping
    public ResponseEntity<List<AssistanceRequest>> getAllRequests() {
        return ResponseEntity.ok(requestService.getAllRequests());
    }

    @GetMapping("/association/{associationId}")
    public ResponseEntity<List<AssistanceRequest>> getRequestsByAssociation(
            @PathVariable UUID associationId) {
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
            @RequestParam com.iset.request.enums.RequestStatus status) {
        return ResponseEntity.ok(
                requestService.updateProgressStatus(id, status));
    }
}