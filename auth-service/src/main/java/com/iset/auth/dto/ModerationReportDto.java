package com.iset.auth.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.iset.auth.entity.ModerationReport;
import com.iset.auth.enums.ModerationAction;
import com.iset.auth.enums.ReportReason;
import com.iset.auth.enums.ReportStatus;
import com.iset.auth.enums.ReportTargetType;

public record ModerationReportDto(
        UUID id,
        UUID reporterId,
        String reporterName,
        ReportTargetType targetType,
        UUID targetId,
        ReportReason reason,
        String details,
        ReportStatus status,
        ModerationAction actionTaken,
        String adminNote,
        UUID resolvedByAdminId,
        LocalDateTime createdAt,
        LocalDateTime resolvedAt) {

    public static ModerationReportDto from(ModerationReport report) {
        return new ModerationReportDto(
                report.getId(),
                report.getReporterId(),
                report.getReporterName(),
                report.getTargetType(),
                report.getTargetId(),
                report.getReason(),
                report.getDetails(),
                report.getStatus(),
                report.getActionTaken(),
                report.getAdminNote(),
                report.getResolvedByAdminId(),
                report.getCreatedAt(),
                report.getResolvedAt());
    }
}
