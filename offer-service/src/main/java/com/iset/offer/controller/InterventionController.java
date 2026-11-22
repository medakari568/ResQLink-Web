package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.ConfirmHelpRequest;
import com.iset.offer.dto.RatingSummary;
import com.iset.offer.entity.Intervention;
import com.iset.offer.enums.InterventionStatus;
import com.iset.offer.security.AuthenticatedUser;
import com.iset.offer.service.InterventionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/interventions")
public class InterventionController {

    private final InterventionService interventionService;

    public InterventionController(
            InterventionService interventionService) {
        this.interventionService = interventionService;
    }

    // Get one intervention by ID
    @GetMapping("/{interventionId}")
    public ResponseEntity<Intervention> getById(
            @PathVariable UUID interventionId) {
        return ResponseEntity.ok(
                interventionService.getInterventionById(interventionId));
    }

    // Get all interventions for a request
    @GetMapping("/request/{requestId}")
    public ResponseEntity<List<Intervention>> getByRequestId(
            @PathVariable UUID requestId) {
        return ResponseEntity.ok(
                interventionService.getInterventionsByRequestId(requestId));
    }

    // Get volunteer intervention history
    @GetMapping("/volunteer")
    public ResponseEntity<List<Intervention>> getByVolunteer(
            @RequestParam(required = false) String volunteerName,
            @RequestParam(required = false) String volunteerKey,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        if (caller != null && !caller.isAdmin()) {
            return ResponseEntity.ok(
                    interventionService.getInterventionsByVolunteerKey(
                            caller.userId().toString()));
        }
        if (volunteerKey != null && !volunteerKey.isBlank()) {
            return ResponseEntity.ok(
                    interventionService.getInterventionsByVolunteerKey(volunteerKey));
        }
        if (volunteerName != null && !volunteerName.isBlank()) {
            return ResponseEntity.ok(
                    interventionService.getInterventionsByVolunteer(volunteerName));
        }
        if (caller != null) {
            return ResponseEntity.ok(
                    interventionService.getInterventionsByVolunteerKey(
                            caller.userId().toString()));
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Volunteer name or key is required");
    }

    // Update intervention status
    @PatchMapping("/{interventionId}/status")
    public ResponseEntity<Intervention> updateStatus(
            @PathVariable UUID interventionId,
            @RequestParam InterventionStatus status,
            @RequestParam(required = false) String volunteerName,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(
                interventionService.updateStatus(
                        interventionId, status, volunteerName, caller));
    }

    @PostMapping("/{interventionId}/confirmation")
    public ResponseEntity<Intervention> confirmHelp(
            @PathVariable UUID interventionId,
            @Valid @RequestBody ConfirmHelpRequest confirmation,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(
                interventionService.confirmHelp(interventionId, confirmation, caller));
    }

    @GetMapping("/rating-summary")
    public ResponseEntity<RatingSummary> getRatingSummary(
            @RequestParam String volunteerName) {
        return ResponseEntity.ok(
                interventionService.getRatingSummary(volunteerName));
    }
}
