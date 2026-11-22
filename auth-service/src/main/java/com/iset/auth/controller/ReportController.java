package com.iset.auth.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.CreateReportRequest;
import com.iset.auth.dto.ModerationReportDto;
import com.iset.auth.security.AuthenticatedUser;
import com.iset.auth.service.ReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public ResponseEntity<ModerationReportDto> createReport(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @Valid @RequestBody CreateReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.createReport(requireUserId(caller), request));
    }

    @GetMapping("/my")
    public ResponseEntity<List<ModerationReportDto>> getMyReports(
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(reportService.getMyReports(requireUserId(caller)));
    }

    private UUID requireUserId(AuthenticatedUser caller) {
        if (caller == null || caller.userId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return caller.userId();
    }
}
