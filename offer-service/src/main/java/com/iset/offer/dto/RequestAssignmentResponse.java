package com.iset.offer.dto;

import java.util.UUID;

public class RequestAssignmentResponse {

    private UUID id;
    private UUID associationId;

    public RequestAssignmentResponse() {
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAssociationId() { return associationId; }
    public void setAssociationId(UUID associationId) { this.associationId = associationId; }
}
