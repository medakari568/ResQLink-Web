
package com.iset.offer.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import com.iset.offer.enums.InterventionStatus;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "interventions")
public class Intervention {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID requestId;

    @Column(nullable = false)
    private UUID offerId;

    @Column(nullable = false)
    private String volunteerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InterventionStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;

    @Column(name = "association_id")
    private UUID associationId;

    @Column(name = "beneficiary_key", length = 36)
    private String beneficiaryKey;

    @Column(name = "volunteer_key", length = 36)
    private String volunteerKey;

    @Column(nullable = false)
    private boolean beneficiaryConfirmed;

    private Integer rating;

    @Column(length = 1000)
    private String ratingComment;

    private LocalDateTime confirmedAt;

    public Intervention() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();

        if (status == null) {
            status = InterventionStatus.PENDING;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public void setRequestId(UUID requestId) {
        this.requestId = requestId;
    }

    public UUID getOfferId() {
        return offerId;
    }

    public void setOfferId(UUID offerId) {
        this.offerId = offerId;
    }

    public String getVolunteerName() {
        return volunteerName;
    }

    public void setVolunteerName(String volunteerName) {
        this.volunteerName = volunteerName;
    }

    public InterventionStatus getStatus() {
        return status;
    }

    public void setStatus(InterventionStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public UUID getAssociationId() {
        return associationId;
    }

    public void setAssociationId(UUID associationId) {
        this.associationId = associationId;
    }

    @JsonIgnore
    public String getBeneficiaryKey() {
        return beneficiaryKey;
    }

    public void setBeneficiaryKey(String beneficiaryKey) {
        this.beneficiaryKey = beneficiaryKey;
    }

    @JsonIgnore
    public String getVolunteerKey() {
        return volunteerKey;
    }

    public void setVolunteerKey(String volunteerKey) {
        this.volunteerKey = volunteerKey;
    }

    public boolean isBeneficiaryConfirmed() {
        return beneficiaryConfirmed;
    }

    public void setBeneficiaryConfirmed(boolean beneficiaryConfirmed) {
        this.beneficiaryConfirmed = beneficiaryConfirmed;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getRatingComment() {
        return ratingComment;
    }

    public void setRatingComment(String ratingComment) {
        this.ratingComment = ratingComment;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }
}
