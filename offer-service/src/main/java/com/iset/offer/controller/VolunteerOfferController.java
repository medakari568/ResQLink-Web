package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.iset.offer.entity.VolunteerOffer;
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
            @RequestParam String volunteerName,
            @RequestParam(required = false) String volunteerKey) {

        VolunteerOffer offer =
                offerService.createOffer(requestId, volunteerName, volunteerKey);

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
            @RequestParam(required = false) UUID associationId) {

        return ResponseEntity.ok(
                offerService.acceptOffer(offerId, associationId));
    }
 // Volunteer withdraws a pending offer
    @PatchMapping("/{offerId}/withdraw")
    public ResponseEntity<VolunteerOffer> withdrawOffer(
            @PathVariable UUID offerId) {

        return ResponseEntity.ok(
                offerService.withdrawOffer(offerId));
    }
}