package com.iset.auth.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.CreateReportRequest;
import com.iset.auth.dto.ModerationReportDto;
import com.iset.auth.entity.ModerationReport;
import com.iset.auth.entity.User;
import com.iset.auth.enums.AccountStatus;
import com.iset.auth.enums.ModerationAction;
import com.iset.auth.enums.ReportStatus;
import com.iset.auth.enums.ReportTargetType;
import com.iset.auth.repository.ModerationReportRepository;
import com.iset.auth.repository.UserRepository;

@Service
public class ReportService {

    private final ModerationReportRepository reportRepository;
    private final UserRepository userRepository;

    public ReportService(
            ModerationReportRepository reportRepository,
            UserRepository userRepository) {
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ModerationReportDto createReport(UUID reporterId, CreateReportRequest request) {
        User reporter = userRepository.findById(reporterId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Reporter account not found"));

        if (reporter.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Reporter account is not active");
        }

        if (request.getTargetType() == ReportTargetType.USER
                && request.getTargetId().equals(reporterId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "You cannot report your own account");
        }

        if (reportRepository.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
                reporterId,
                request.getTargetType(),
                request.getTargetId(),
                ReportStatus.OPEN)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have an open report for this target");
        }

        ModerationReport report = new ModerationReport();
        report.setReporterId(reporterId);
        report.setReporterName(reporter.getFullName());
        report.setTargetType(request.getTargetType());
        report.setTargetId(request.getTargetId());
        report.setReason(request.getReason());
        report.setDetails(request.getDetails().trim());
        report.setStatus(ReportStatus.OPEN);
        report.setActionTaken(ModerationAction.NONE);

        return ModerationReportDto.from(reportRepository.save(report));
    }

    @Transactional(readOnly = true)
    public List<ModerationReportDto> getMyReports(UUID reporterId) {
        return reportRepository.findByReporterIdOrderByCreatedAtDesc(reporterId).stream()
                .map(ModerationReportDto::from)
                .toList();
    }
}
