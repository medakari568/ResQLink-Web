package com.iset.offer.dto;

import java.util.UUID;

public class RequestAssignmentResponse {

    private UUID id;
    private UUID associationId;
    private String beneficiaryKey;
    private String title;
    private String location;
    private String preferredDate;
    private String status;

    public RequestAssignmentResponse() {
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAssociationId() { return associationId; }
    public void setAssociationId(UUID associationId) { this.associationId = associationId; }
    public String getBeneficiaryKey() { return beneficiaryKey; }
    public void setBeneficiaryKey(String beneficiaryKey) { this.beneficiaryKey = beneficiaryKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getPreferredDate() { return preferredDate; }
    public void setPreferredDate(String preferredDate) { this.preferredDate = preferredDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
