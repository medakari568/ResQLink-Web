package com.iset.offer.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.iset.offer.enums.OfferStatus;

@Entity
@Table(name = "volunteer_offers")
public class VolunteerOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String volunteerName;

    @Column(name = "volunteer_key", length = 36)
    private String volunteerKey;

    private LocalDateTime offeredAt;

    @Column(nullable = false)
    private UUID requestId;

    @PrePersist
    protected void onCreate() {
        offeredAt = LocalDateTime.now();
        status = OfferStatus.PENDING;
    }

    public VolunteerOffer() {
    }

    public UUID getId() {
        return id;
    }

    public String getVolunteerName() {
        return volunteerName;
    }

    public void setVolunteerName(String volunteerName) {
        this.volunteerName = volunteerName;
    }

    @JsonIgnore
    public String getVolunteerKey() {
        return volunteerKey;
    }

    public void setVolunteerKey(String volunteerKey) {
        this.volunteerKey = volunteerKey;
    }

    public LocalDateTime getOfferedAt() {
        return offeredAt;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public void setRequestId(UUID requestId) {
        this.requestId = requestId;
    }
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OfferStatus status;
    public OfferStatus getStatus() {
        return status;
    }

    public void setStatus(OfferStatus status) {
        this.status = status;
    }
}