
package com.iset.offer.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.entity.Intervention;
import com.iset.offer.entity.VolunteerOffer;
import com.iset.offer.enums.InterventionStatus;
import com.iset.offer.repository.InterventionRepository;

@Service
public class InterventionService {

    private final InterventionRepository interventionRepository;

    public InterventionService(
            InterventionRepository interventionRepository) {
        this.interventionRepository = interventionRepository;
    }

    // Create an intervention after an offer is accepted
    @Transactional
    public Intervention createIntervention(VolunteerOffer offer) {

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
            InterventionStatus newStatus) {

        Intervention intervention = interventionRepository
                .findById(interventionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Intervention not found"));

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

        intervention.setStatus(newStatus);

        return interventionRepository.save(intervention);
    }
}
