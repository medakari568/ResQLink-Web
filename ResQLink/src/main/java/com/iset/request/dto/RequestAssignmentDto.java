package com.iset.request.dto;

import java.util.UUID;

import com.iset.request.enums.RequestStatus;

public class RequestAssignmentDto {

    private UUID id;
    private UUID associationId;
    private String beneficiaryKey;
    private String title;
    private RequestStatus status;

    public RequestAssignmentDto(
            UUID id,
            UUID associationId,
            String beneficiaryKey,
            String title,
            RequestStatus status) {
        this.id = id;
        this.associationId = associationId;
        this.beneficiaryKey = beneficiaryKey;
        this.title = title;
        this.status = status;
    }

    public UUID getId() { return id; }
    public UUID getAssociationId() { return associationId; }
    public String getBeneficiaryKey() { return beneficiaryKey; }
    public String getTitle() { return title; }
    public RequestStatus getStatus() { return status; }
}
