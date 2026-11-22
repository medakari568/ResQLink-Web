package com.iset.auth.dto;

import com.iset.auth.enums.ModerationAction;
import com.iset.auth.enums.ReportStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ResolveReportRequest {

    @NotNull(message = "Resolution status is required")
    private ReportStatus resolution;

    @NotNull(message = "Moderation action is required")
    private ModerationAction action;

    @Size(max = 1000, message = "Admin note must not exceed 1000 characters")
    private String adminNote;

    public ReportStatus getResolution() {
        return resolution;
    }

    public void setResolution(ReportStatus resolution) {
        this.resolution = resolution;
    }

    public ModerationAction getAction() {
        return action;
    }

    public void setAction(ModerationAction action) {
        this.action = action;
    }

    public String getAdminNote() {
        return adminNote;
    }

    public void setAdminNote(String adminNote) {
        this.adminNote = adminNote;
    }
}
