package com.iset.offer.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.AssociationStatistics;
import com.iset.offer.security.AuthenticatedUser;
import com.iset.offer.service.AssociationStatisticsService;

@RestController
@RequestMapping("/api/interventions/association")
public class AssociationStatisticsController {

    private final AssociationStatisticsService service;

    public AssociationStatisticsController(AssociationStatisticsService service) {
        this.service = service;
    }

    @GetMapping("/{associationId}/statistics")
    public ResponseEntity<AssociationStatistics> statistics(
            @PathVariable UUID associationId,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        if (caller != null && !caller.isAdmin()) {
            if (caller.associationId() == null || !caller.associationId().equals(associationId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only view statistics for your own association");
            }
        }
        return ResponseEntity.ok(service.getStatistics(associationId));
    }
}
