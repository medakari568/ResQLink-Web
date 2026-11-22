
package com.iset.offer.service;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.RequestAssignmentResponse;
import com.iset.offer.entity.VolunteerOffer;
import com.iset.offer.enums.OfferStatus;
import com.iset.offer.repository.VolunteerOfferRepository;
import com.iset.offer.security.AuthenticatedUser;
import org.springframework.web.client.RestTemplate;

@Service
public class VolunteerOfferService {

    private final VolunteerOfferRepository offerRepository;
    private final RestTemplate restTemplate;
    private final InterventionService interventionService;
    private final UserNotificationService notificationService;
    private final String requestServiceUrl;

    public VolunteerOfferService(
            VolunteerOfferRepository offerRepository,
            RestTemplate restTemplate,
            InterventionService interventionService,
            UserNotificationService notificationService,
            @Value("${resqlink.request-service.url:http://localhost:8080}")
            String requestServiceUrl) {

        this.offerRepository = offerRepository;
        this.restTemplate = restTemplate;
        this.interventionService = interventionService;
        this.notificationService = notificationService;
        this.requestServiceUrl = requestServiceUrl;
    }

    @Transactional
    public VolunteerOffer createOffer(
            UUID requestId, String volunteerName, String volunteerKey) {

        RequestAssignmentResponse request = loadRequest(requestId);
        if (!"OPEN".equals(request.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Offers can only be made on open requests");
        }

        VolunteerOffer offer = new VolunteerOffer();
        offer.setRequestId(requestId);
        offer.setVolunteerName(volunteerName);
        offer.setVolunteerKey(normalizeVolunteerKey(volunteerKey, volunteerName));
        VolunteerOffer saved = offerRepository.save(offer);
        notificationService.notify(
                request.getBeneficiaryKey(),
                "BENEFICIARY",
                "NEW_OFFER",
                "New volunteer offer",
                volunteerName + " offered to help with \"" + request.getTitle() + "\".",
                requestId,
                null);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<VolunteerOffer> getOffersByRequestId(UUID requestId) {
        return offerRepository.findByRequestId(requestId);
    }

    @Transactional
    public VolunteerOffer acceptOffer(UUID offerId, UUID associationId) {
        return acceptOffer(offerId, associationId, null);
    }

    @Transactional
    public VolunteerOffer acceptOffer(
            UUID offerId, UUID associationId, AuthenticatedUser caller) {

        VolunteerOffer selectedOffer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Offer not found"));

        if (selectedOffer.getStatus() != OfferStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only pending offers can be accepted");
        }

        UUID requestId = selectedOffer.getRequestId();
        RequestAssignmentResponse request = loadRequest(requestId);
        verifyAcceptPermission(request, associationId, caller);

        List<VolunteerOffer> offers =
                offerRepository.findByRequestId(requestId);

        // Update request-service first
        String url = requestServiceUrl + "/api/requests/"
                + requestId + "/assign";

        restTemplate.patchForObject(url, null, Object.class);

        // Update offer statuses
        for (VolunteerOffer offer : offers) {

            if (offer.getId().equals(offerId)) {
                offer.setStatus(OfferStatus.ACCEPTED);
                notificationService.notify(
                        offer.getVolunteerKey(),
                        "VOLUNTEER",
                        "OFFER_ACCEPTED",
                        "Your offer was accepted",
                        "You were selected to help with \"" + request.getTitle() + "\".",
                        requestId,
                        null);

            } else if (offer.getStatus() == OfferStatus.PENDING) {
                offer.setStatus(OfferStatus.REJECTED);
                notificationService.notify(
                        offer.getVolunteerKey(),
                        "VOLUNTEER",
                        "OFFER_NOT_SELECTED",
                        "Another volunteer was selected",
                        "Another volunteer was selected for \"" + request.getTitle() + "\".",
                        requestId,
                        null);
            }
            // WITHDRAWN offers remain WITHDRAWN
        }

        // Create intervention for the accepted offer
        interventionService.createIntervention(
                selectedOffer, request.getAssociationId(),
                request.getBeneficiaryKey());

        offerRepository.saveAll(offers);

        return selectedOffer;
    }

    private RequestAssignmentResponse loadRequest(UUID requestId) {
        RequestAssignmentResponse request = restTemplate.getForObject(
                requestServiceUrl + "/api/requests/assignment/" + requestId,
                RequestAssignmentResponse.class);
        if (request == null || request.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Request not found");
        }
        return request;
    }

    private String normalizeVolunteerKey(String key, String name) {
        String normalized = key == null || key.isBlank()
                ? name.trim().toLowerCase() : key.trim();
        if (normalized.length() > 36) {
            if (key != null && !key.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Volunteer key must not exceed 36 characters");
            }
            normalized = normalized.substring(0, 36);
        }
        return normalized;
    }

    @Transactional
    public VolunteerOffer withdrawOffer(UUID offerId) {
        return withdrawOffer(offerId, null);
    }

    @Transactional
    public VolunteerOffer withdrawOffer(UUID offerId, AuthenticatedUser caller) {

        VolunteerOffer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Offer not found"));

        if (caller != null && !caller.isAdmin()) {
            if (offer.getVolunteerKey() == null
                    || !caller.userId().toString().equals(offer.getVolunteerKey())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "You can only withdraw your own offers");
            }
        }

        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending offers can be withdrawn");
        }

        offer.setStatus(OfferStatus.WITHDRAWN);

        return offerRepository.save(offer);
    }

    private void verifyAcceptPermission(
            RequestAssignmentResponse request,
            UUID associationId,
            AuthenticatedUser caller) {
        if (caller == null) {
            if (associationId != null && !associationId.equals(request.getAssociationId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "This request does not belong to the selected association");
            }
            return;
        }
        if (caller.isAdmin()) {
            return;
        }
        if (caller.isBeneficiary()) {
            if (request.getBeneficiaryKey() == null
                    || !caller.userId().toString().equals(request.getBeneficiaryKey())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only accept offers for your own requests");
            }
            if (associationId != null && !associationId.equals(request.getAssociationId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "This request does not belong to the selected association");
            }
            return;
        }
        if (caller.isCoordinator()) {
            if (!caller.associationVerified()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your association must be verified before accepting offers");
            }
            if (caller.associationId() == null
                    || !caller.associationId().equals(request.getAssociationId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "This request does not belong to your association");
            }
            if (associationId != null && !associationId.equals(caller.associationId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "This request does not belong to the selected association");
            }
            return;
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Insufficient permissions to accept offers");
    }
}
