package com.iset.offer.service;

import java.util.Arrays;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.AssociationRequestSnapshot;
import com.iset.offer.dto.AssociationStatistics;
import com.iset.offer.entity.Intervention;
import com.iset.offer.enums.InterventionStatus;
import com.iset.offer.repository.InterventionRepository;

@Service
public class AssociationStatisticsService {

    private final RestTemplate restTemplate;
    private final InterventionRepository interventionRepository;
    private final String requestServiceUrl;

    public AssociationStatisticsService(
            RestTemplate restTemplate,
            InterventionRepository interventionRepository,
            @Value("${resqlink.request-service.url:http://localhost:8080}")
            String requestServiceUrl) {
        this.restTemplate = restTemplate;
        this.interventionRepository = interventionRepository;
        this.requestServiceUrl = requestServiceUrl;
    }

    public AssociationStatistics getStatistics(UUID associationId) {
        if (associationId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Association ID is required");
        }

        AssociationRequestSnapshot[] response;
        try {
            response = restTemplate.getForObject(
                    requestServiceUrl + "/api/requests/association/" + associationId,
                    AssociationRequestSnapshot[].class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not load association requests",
                    exception);
        }

        AssociationRequestSnapshot[] requests = response == null
                ? new AssociationRequestSnapshot[0] : response;
        int completed = (int) Arrays.stream(requests)
                .filter(request -> "COMPLETED".equals(request.getStatus()))
                .count();
        int pending = (int) Arrays.stream(requests)
                .filter(request -> "OPEN".equals(request.getStatus())
                        || "ASSIGNED".equals(request.getStatus()))
                .count();

        var interventions = interventionRepository.findByAssociationId(associationId);
        int ongoing = (int) interventions.stream()
                .filter(item -> item.getStatus() == InterventionStatus.IN_PROGRESS)
                .count();
        int volunteers = (int) interventions.stream()
                .map(item -> item.getVolunteerKey() == null
                        || item.getVolunteerKey().isBlank()
                        ? item.getVolunteerName() : item.getVolunteerKey())
                .filter(key -> key != null && !key.isBlank())
                .distinct()
                .count();

        return new AssociationStatistics(
                requests.length, completed, pending, ongoing, volunteers);
    }
}
