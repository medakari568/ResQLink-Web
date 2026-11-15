package com.iset.request.service;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iset.request.dto.CreateAssistanceRequestDto;
import com.iset.request.entity.AssistanceRequest;
import com.iset.request.enums.RequestStatus;
import com.iset.request.repository.AssistanceRequestRepository;
import java.util.List;
import java.time.LocalDate;
import com.iset.request.enums.RequestCategory;

@Service
public class AssistanceRequestService {

    private final AssistanceRequestRepository requestRepository;

    public AssistanceRequestService(AssistanceRequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    @Transactional
    public AssistanceRequest createRequest(CreateAssistanceRequestDto dto) {

        AssistanceRequest request = new AssistanceRequest();

        request.setTitle(dto.getTitle());
        request.setDescription(dto.getDescription());
        request.setLocation(dto.getLocation());
        request.setPreferredDate(dto.getPreferredDate());
        request.setCategory(dto.getCategory());

        return requestRepository.save(request);
    }
    @Transactional
    public AssistanceRequest updateRequest(
            UUID id,
            CreateAssistanceRequestDto dto) {

        AssistanceRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Request not found"));

        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only open requests can be updated");
        }

        request.setTitle(dto.getTitle());
        request.setDescription(dto.getDescription());
        request.setLocation(dto.getLocation());
        request.setPreferredDate(dto.getPreferredDate());
        request.setCategory(dto.getCategory());

        return requestRepository.save(request);
    }

    @Transactional
    public AssistanceRequest cancelRequest(UUID id) {

        AssistanceRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Request not found"));

        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only open requests can be cancelled");
        }

        request.setStatus(RequestStatus.CANCELLED);

        return requestRepository.save(request);
    }
    @Transactional(readOnly = true)
    public AssistanceRequest getRequestById(UUID id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Request not found"));
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequest> getAllRequests() {
        return requestRepository.findAll();
    }
    @Transactional(readOnly = true)
    public List<AssistanceRequest> getAvailableRequests() {
        return requestRepository.findByStatus(RequestStatus.OPEN);
    }
    @Transactional(readOnly = true)
    public List<AssistanceRequest> filterAvailableRequests(
            RequestCategory category,
            String location,
            LocalDate preferredDate) {

        List<AssistanceRequest> requests =
                requestRepository.findByStatus(RequestStatus.OPEN);

        return requests.stream()
                .filter(request -> category == null
                        || request.getCategory() == category)
                .filter(request -> location == null
                        || request.getLocation().toLowerCase()
                                .contains(location.toLowerCase()))
                .filter(request -> preferredDate == null
                        || request.getPreferredDate().equals(preferredDate))
                .toList();
    }
    @Transactional
    public AssistanceRequest assignRequest(UUID id) {

        AssistanceRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (request.getStatus() != RequestStatus.OPEN) {
            throw new RuntimeException("Only OPEN requests can be assigned");
        }

        request.setStatus(RequestStatus.ASSIGNED);

        return requestRepository.save(request);
    }
}