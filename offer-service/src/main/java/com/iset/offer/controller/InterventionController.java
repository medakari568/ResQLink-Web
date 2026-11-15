
package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.iset.offer.entity.Intervention;
import com.iset.offer.enums.InterventionStatus;
import com.iset.offer.service.InterventionService;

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
            @RequestParam String volunteerName) {
        return ResponseEntity.ok(
                interventionService.getInterventionsByVolunteer(volunteerName));
    }

    // Update intervention status
    @PatchMapping("/{interventionId}/status")
    public ResponseEntity<Intervention> updateStatus(
            @PathVariable UUID interventionId,
            @RequestParam InterventionStatus status) {
        return ResponseEntity.ok(
                interventionService.updateStatus(interventionId, status));
    }
}
