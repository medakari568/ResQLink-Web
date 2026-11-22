package com.iset.auth.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.auth.entity.ModerationReport;
import com.iset.auth.enums.ReportStatus;
import com.iset.auth.enums.ReportTargetType;

public interface ModerationReportRepository extends JpaRepository<ModerationReport, UUID> {

    boolean existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
            UUID reporterId,
            ReportTargetType targetType,
            UUID targetId,
            ReportStatus status);

    List<ModerationReport> findByReporterIdOrderByCreatedAtDesc(UUID reporterId);

    List<ModerationReport> findAllByOrderByCreatedAtDesc();

    List<ModerationReport> findByStatusOrderByCreatedAtDesc(ReportStatus status);
}
