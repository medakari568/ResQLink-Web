package com.iset.auth.dto;

import com.iset.auth.enums.VerificationStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class VerifyAssociationRequest {

    @NotNull(message = "Verification decision is required")
    private VerificationStatus decision;

    @Size(max = 500, message = "Note must not exceed 500 characters")
    private String note;

    public VerificationStatus getDecision() {
        return decision;
    }

    public void setDecision(VerificationStatus decision) {
        this.decision = decision;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
