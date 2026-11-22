package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.entity.VolunteerOffer;
import com.iset.offer.security.AuthenticatedUser;
import com.iset.offer.service.VolunteerOfferService;

@RestController
@RequestMapping("/api/offers")
public class VolunteerOfferController {

    private final VolunteerOfferService offerService;

    public VolunteerOfferController(VolunteerOfferService offerService) {
        this.offerService = offerService;
    }

    // US-07: Volunteer submits an offer
    @PostMapping
    public ResponseEntity<VolunteerOffer> createOffer(
            @RequestParam UUID requestId,
            @RequestParam(required = false) String volunteerName,
            @RequestParam(required = false) String volunteerKey,
            @AuthenticationPrincipal AuthenticatedUser caller) {

        String effectiveKey = volunteerKey;
        String effectiveName = volunteerName;
        if (caller != null) {
            if (!caller.isAdmin()) {
                effectiveKey = caller.userId().toString();
                if (caller.fullName() != null && !caller.fullName().isBlank()) {
                    effectiveName = caller.fullName();
                }
            } else {
                if (effectiveKey == null || effectiveKey.isBlank()) {
                    effectiveKey = caller.userId().toString();
                }
                if (effectiveName == null || effectiveName.isBlank()) {
                    effectiveName = caller.fullName();
                }
            }
        }
        if (effectiveName == null || effectiveName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Volunteer name is required");
        }

        VolunteerOffer offer =
                offerService.createOffer(requestId, effectiveName.trim(), effectiveKey);

        return ResponseEntity.status(HttpStatus.CREATED).body(offer);
    }

    // US-08: Beneficiary views offers for a request
    @GetMapping("/request/{requestId}")
    public ResponseEntity<List<VolunteerOffer>> getOffersByRequestId(
            @PathVariable UUID requestId) {

        return ResponseEntity.ok(
                offerService.getOffersByRequestId(requestId));
    }

    // US-09: Beneficiary accepts an offer
    @PatchMapping("/{offerId}/accept")
    public ResponseEntity<VolunteerOffer> acceptOffer(
            @PathVariable UUID offerId,
            @RequestParam(required = false) UUID associationId,
            @AuthenticationPrincipal AuthenticatedUser caller) {

        return ResponseEntity.ok(
                offerService.acceptOffer(offerId, associationId, caller));
    }

    // Volunteer withdraws a pending offer
    @PatchMapping("/{offerId}/withdraw")
    public ResponseEntity<VolunteerOffer> withdrawOffer(
            @PathVariable UUID offerId,
            @AuthenticationPrincipal AuthenticatedUser caller) {

        return ResponseEntity.ok(
                offerService.withdrawOffer(offerId, caller));
    }
}
