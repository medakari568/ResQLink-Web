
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
import com.iset.offer.repository.VolunteerOfferRepository;
import com.iset.offer.enums.OfferStatus;
import org.springframework.web.client.RestTemplate;

@Service
public class VolunteerOfferService {

    private final VolunteerOfferRepository offerRepository;
    private final RestTemplate restTemplate;
    private final InterventionService interventionService;
    private final String requestServiceUrl;

    public VolunteerOfferService(
            VolunteerOfferRepository offerRepository,
            RestTemplate restTemplate,
            InterventionService interventionService,
            @Value("${resqlink.request-service.url:http://localhost:8080}")
            String requestServiceUrl) {

        this.offerRepository = offerRepository;
        this.restTemplate = restTemplate;
        this.interventionService = interventionService;
        this.requestServiceUrl = requestServiceUrl;
    }

    @Transactional
    public VolunteerOffer createOffer(UUID requestId, String volunteerName) {

        VolunteerOffer offer = new VolunteerOffer();
        offer.setRequestId(requestId);
        offer.setVolunteerName(volunteerName);

        return offerRepository.save(offer);
    }

    @Transactional(readOnly = true)
    public List<VolunteerOffer> getOffersByRequestId(UUID requestId) {
        return offerRepository.findByRequestId(requestId);
    }

    @Transactional
    public VolunteerOffer acceptOffer(UUID offerId, UUID associationId) {

        VolunteerOffer selectedOffer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Offer not found"));

        if (selectedOffer.getStatus() != OfferStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only pending offers can be accepted");
        }

        UUID requestId = selectedOffer.getRequestId();
        RequestAssignmentResponse request = restTemplate.getForObject(
                requestServiceUrl + "/api/requests/" + requestId,
                RequestAssignmentResponse.class);
        if (request == null || request.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Request service did not return the request");
        }
        if (associationId != null
                && !associationId.equals(request.getAssociationId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This request does not belong to the selected association");
        }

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

            } else if (offer.getStatus() == OfferStatus.PENDING) {
                offer.setStatus(OfferStatus.REJECTED);
            }
            // WITHDRAWN offers remain WITHDRAWN
        }

        // Create intervention for the accepted offer
        interventionService.createIntervention(
                selectedOffer, request.getAssociationId());

        offerRepository.saveAll(offers);

        return selectedOffer;
    }

    @Transactional
    public VolunteerOffer withdrawOffer(UUID offerId) {

        VolunteerOffer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Offer not found"));

        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending offers can be withdrawn");
        }

        offer.setStatus(OfferStatus.WITHDRAWN);

        return offerRepository.save(offer);
    }
}
