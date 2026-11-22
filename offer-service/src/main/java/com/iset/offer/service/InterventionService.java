
package com.iset.offer.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.ConfirmHelpRequest;
import com.iset.offer.dto.RatingSummary;
import com.iset.offer.entity.Intervention;
import com.iset.offer.entity.VolunteerOffer;
import com.iset.offer.enums.InterventionStatus;
import com.iset.offer.repository.InterventionRepository;
import com.iset.offer.security.AuthenticatedUser;

@Service
public class InterventionService {

    private final InterventionRepository interventionRepository;
    private final RestTemplate restTemplate;
    private final String requestServiceUrl;
    private final UserNotificationService notificationService;

    public InterventionService(
            InterventionRepository interventionRepository,
            RestTemplate restTemplate,
            UserNotificationService notificationService,
            @Value("${resqlink.request-service.url:http://localhost:8080}")
            String requestServiceUrl) {
        this.interventionRepository = interventionRepository;
        this.restTemplate = restTemplate;
        this.notificationService = notificationService;
        this.requestServiceUrl = requestServiceUrl;
    }

    // Create an intervention after an offer is accepted
    @Transactional
    public Intervention createIntervention(
            VolunteerOffer offer, UUID associationId, String beneficiaryKey) {

        if (offer == null || offer.getStatus() !=
                com.iset.offer.enums.OfferStatus.ACCEPTED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "An intervention requires an accepted offer");
        }

        // Prevent duplicate interventions for the same offer
        return interventionRepository.findByOfferId(offer.getId())
                .orElseGet(() -> {

                    Intervention intervention = new Intervention();

                    intervention.setRequestId(offer.getRequestId());
                    intervention.setOfferId(offer.getId());
                    intervention.setVolunteerName(offer.getVolunteerName());
                    intervention.setAssociationId(associationId);
                    intervention.setBeneficiaryKey(beneficiaryKey);
                    intervention.setVolunteerKey(offer.getVolunteerKey());
                    intervention.setStatus(InterventionStatus.PENDING);

                    return interventionRepository.save(intervention);
                });
    }

    // Beneficiary tracks interventions for a request
    @Transactional(readOnly = true)
    public List<Intervention> getInterventionsByRequestId(UUID requestId) {

        return interventionRepository.findByRequestId(requestId);
    }

    // Volunteer views their intervention history
    @Transactional(readOnly = true)
    public List<Intervention> getInterventionsByVolunteer(
            String volunteerName) {

        return interventionRepository.findByVolunteerName(volunteerName);
    }

    @Transactional(readOnly = true)
    public List<Intervention> getInterventionsByVolunteerKey(String volunteerKey) {
        if (volunteerKey == null || volunteerKey.isBlank()
                || volunteerKey.length() > 36) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A valid volunteer key is required");
        }
        return interventionRepository
                .findByVolunteerKeyOrderByCreatedAtDesc(volunteerKey.trim());
    }

    @Transactional(readOnly = true)
    public Intervention getInterventionById(UUID interventionId) {

        return interventionRepository.findById(interventionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Intervention not found"));
    }

    // Volunteer updates intervention progress
    @Transactional
    public Intervention updateStatus(
            UUID interventionId,
            InterventionStatus newStatus,
            String volunteerName) {
        return updateStatus(interventionId, newStatus, volunteerName, null);
    }

    @Transactional
    public Intervention updateStatus(
            UUID interventionId,
            InterventionStatus newStatus,
            String volunteerName,
            AuthenticatedUser caller) {

        Intervention intervention = interventionRepository
                .findByIdForUpdate(interventionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Intervention not found"));

        verifyAssignedVolunteer(intervention, volunteerName, caller);

        InterventionStatus currentStatus = intervention.getStatus();

        if (currentStatus == InterventionStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Completed interventions cannot be modified");
        }

        if (currentStatus == InterventionStatus.PENDING
                && newStatus == InterventionStatus.IN_PROGRESS) {

            intervention.setStartedAt(LocalDateTime.now());

        } else if (currentStatus == InterventionStatus.IN_PROGRESS
                && newStatus == InterventionStatus.COMPLETED) {

            intervention.setCompletedAt(LocalDateTime.now());

        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid intervention status transition");
        }

        updateRequestStatus(intervention.getRequestId(), newStatus);
        intervention.setStatus(newStatus);
        Intervention saved = interventionRepository.save(intervention);
        String statusText = newStatus == InterventionStatus.IN_PROGRESS
                ? "started" : "completed";
        notificationService.notify(
                intervention.getBeneficiaryKey(),
                "BENEFICIARY",
                "INTERVENTION_STATUS_CHANGED",
                "Intervention update",
                intervention.getVolunteerName() + " " + statusText
                        + " the help intervention.",
                intervention.getRequestId(),
                intervention.getId());
        notificationService.notify(
                intervention.getVolunteerKey(),
                "VOLUNTEER",
                "INTERVENTION_STATUS_CHANGED",
                "Intervention update",
                "Your intervention was marked " + newStatus.name().toLowerCase() + ".",
                intervention.getRequestId(),
                intervention.getId());
        return saved;
    }

    @Transactional
    public Intervention confirmHelp(
            UUID interventionId, ConfirmHelpRequest confirmation) {
        return confirmHelp(interventionId, confirmation, null);
    }

    @Transactional
    public Intervention confirmHelp(
            UUID interventionId,
            ConfirmHelpRequest confirmation,
            AuthenticatedUser caller) {
        Intervention intervention = interventionRepository
                .findByIdForUpdate(interventionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Intervention not found"));
        if (caller != null && !caller.isAdmin()) {
            boolean ownsByBeneficiary = caller.userId().toString()
                    .equals(intervention.getBeneficiaryKey());
            boolean ownsByAssociation = caller.associationId() != null
                    && caller.associationId().equals(intervention.getAssociationId());
            if (!ownsByBeneficiary && !ownsByAssociation) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only the beneficiary or association owner can confirm this intervention");
            }
        }
        if (intervention.getStatus() != InterventionStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Help can only be confirmed after the intervention is completed");
        }
        if (intervention.isBeneficiaryConfirmed()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This intervention has already been confirmed and rated");
        }
        if (confirmation.getRating() < 1 || confirmation.getRating() > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5");
        }
        intervention.setBeneficiaryConfirmed(true);
        intervention.setRating(confirmation.getRating());
        intervention.setRatingComment(
                confirmation.getComment() == null
                        ? null : confirmation.getComment().trim());
        intervention.setConfirmedAt(LocalDateTime.now());
        return interventionRepository.save(intervention);
    }

    @Transactional(readOnly = true)
    public RatingSummary getRatingSummary(String volunteerName) {
        if (volunteerName == null || volunteerName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Volunteer name is required");
        }
        List<Integer> ratings = interventionRepository
                .findByVolunteerName(volunteerName.trim()).stream()
                .filter(Intervention::isBeneficiaryConfirmed)
                .map(Intervention::getRating)
                .filter(Objects::nonNull)
                .toList();
        double average = ratings.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        return new RatingSummary(average, ratings.size());
    }

    private void verifyAssignedVolunteer(
            Intervention intervention,
            String volunteerName,
            AuthenticatedUser caller) {
        if (caller == null) {
            if (volunteerName == null
                    || !intervention.getVolunteerName().equalsIgnoreCase(volunteerName.trim())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only the assigned volunteer can update this intervention");
            }
            return;
        }
        if (caller.isAdmin()) {
            return;
        }
        if (intervention.getVolunteerKey() != null && !intervention.getVolunteerKey().isBlank()) {
            if (!caller.userId().toString().equals(intervention.getVolunteerKey())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only the assigned volunteer can update this intervention");
            }
            return;
        }
        String candidateName = caller.fullName() != null && !caller.fullName().isBlank()
                ? caller.fullName().trim()
                : (volunteerName == null ? null : volunteerName.trim());
        if (candidateName == null
                || !intervention.getVolunteerName().equalsIgnoreCase(candidateName)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the assigned volunteer can update this intervention");
        }
    }

    private void updateRequestStatus(
            UUID requestId, InterventionStatus status) {
        restTemplate.patchForObject(
                requestServiceUrl + "/api/requests/" + requestId
                        + "/status?status=" + status.name(),
                null,
                Object.class);
    }
}
