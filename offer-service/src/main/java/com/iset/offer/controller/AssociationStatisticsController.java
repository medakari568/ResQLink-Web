package com.iset.offer.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.iset.offer.dto.AssociationStatistics;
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
            @PathVariable UUID associationId) {
        return ResponseEntity.ok(service.getStatistics(associationId));
    }
}
