package com.iset.request.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.request.dto.CreateAssistanceRequestDto;
import com.iset.request.entity.AssistanceRequest;
import com.iset.request.enums.RequestCategory;
import com.iset.request.enums.RequestStatus;
import com.iset.request.repository.AssistanceRequestRepository;
import com.iset.request.security.AuthenticatedUser;

@Service
public class AssistanceRequestService {

    private final AssistanceRequestRepository requestRepository;

    public AssistanceRequestService(
            AssistanceRequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    @Transactional
    public AssistanceRequest createRequest(CreateAssistanceRequestDto dto) {
        return createRequest(dto, null);
    }

    @Transactional
    public AssistanceRequest createRequest(
            CreateAssistanceRequestDto dto, AuthenticatedUser caller) {
        bindCallerIdentityForCreate(dto, caller);
        validateAssociation(dto);
        AssistanceRequest request = new AssistanceRequest();
        applyDetails(request, dto);
        request.setAssociationId(dto.getAssociationId());
        request.setAssociationName(normalizedAssociationName(dto));
        request.setBeneficiaryKey(normalizedKey(dto.getBeneficiaryKey()));
        return requestRepository.save(request);
    }

    @Transactional
    public AssistanceRequest updateRequest(
            UUID id, CreateAssistanceRequestDto dto) {
        return updateRequest(id, dto, null);
    }

    @Transactional
    public AssistanceRequest updateRequest(
            UUID id, CreateAssistanceRequestDto dto, AuthenticatedUser caller) {
        AssistanceRequest request = getRequestForUpdate(id);
        if (caller == null) {
            requireAssociationOwner(request, dto.getAssociationId());
        } else {
            requireCallerOwnsRequest(request, caller);
            preserveOwnershipForUpdate(request, dto, caller);
        }
        requireOpen(request, "Only open requests can be updated");
        validateAssociation(dto);
        applyDetails(request, dto);
        request.setAssociationId(dto.getAssociationId());
        request.setAssociationName(normalizedAssociationName(dto));
        if (dto.getBeneficiaryKey() != null) {
            request.setBeneficiaryKey(normalizedKey(dto.getBeneficiaryKey()));
        }
        return requestRepository.save(request);
    }

    @Transactional
    public AssistanceRequest cancelRequest(UUID id) {
        return cancelRequest(id, null);
    }

    @Transactional
    public AssistanceRequest cancelRequest(UUID id, AuthenticatedUser caller) {
        AssistanceRequest request = getRequestForUpdate(id);
        if (caller != null) {
            requireCallerOwnsRequest(request, caller);
        }
        requireOpen(request, "Only open requests can be cancelled");
        request.setStatus(RequestStatus.CANCELLED);
        return requestRepository.save(request);
    }

    @Transactional
    public void deleteAssociationRequest(UUID id, UUID associationId) {
        deleteRequest(id, associationId, null);
    }

    @Transactional
    public void deleteRequest(UUID id, UUID associationId, AuthenticatedUser caller) {
        AssistanceRequest request = getRequestForUpdate(id);
        if (caller == null) {
            requireAssociationOwner(request, associationId);
        } else {
            requireCallerOwnsRequest(request, caller);
            if (!caller.isAdmin()
                    && associationId != null
                    && !associationId.equals(request.getAssociationId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "This request does not belong to the selected association");
            }
        }
        requireOpen(request, "Only open requests can be deleted");
        request.setDeleted(true);
        requestRepository.save(request);
    }

    @Transactional
    public AssistanceRequest moderateRemoveRequest(UUID id) {
        AssistanceRequest request = getRequestForUpdate(id);
        request.setDeleted(true);
        if (request.getStatus() == RequestStatus.OPEN) {
            request.setStatus(RequestStatus.CANCELLED);
        }
        return requestRepository.save(request);
    }

    @Transactional(readOnly = true)
    public AssistanceRequest getRequestById(UUID id) {
        AssistanceRequest request = requestRepository.findById(id)
                .orElseThrow(() -> notFound());
        if (request.isDeleted()) {
            throw notFound();
        }
        return request;
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequest> getAllRequests() {
        return requestRepository.findAllByDeletedFalse();
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequest> getMyRequests(AuthenticatedUser caller) {
        if (caller == null || caller.userId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (caller.isCoordinator() && caller.associationId() != null) {
            return requestRepository.findByAssociationIdAndDeletedFalse(
                    caller.associationId());
        }
        return requestRepository.findByBeneficiaryKeyAndDeletedFalse(
                caller.userId().toString());
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequest> getRequestsByAssociation(UUID associationId) {
        if (associationId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Association ID is required");
        }
        return requestRepository.findByAssociationIdAndDeletedFalse(
                associationId);
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequest> getAvailableRequests() {
        return requestRepository.findByStatusAndDeletedFalse(
                RequestStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequest> filterAvailableRequests(
            RequestCategory category, String location, LocalDate preferredDate) {
        return getAvailableRequests().stream()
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
        AssistanceRequest request = getRequestForUpdate(id);
        requireOpen(request, "Only open requests can be assigned");
        request.setStatus(RequestStatus.ASSIGNED);
        return requestRepository.save(request);
    }

    @Transactional
    public AssistanceRequest updateProgressStatus(
            UUID id, RequestStatus status) {
        if (status != RequestStatus.IN_PROGRESS
                && status != RequestStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only intervention progress statuses are accepted");
        }
        AssistanceRequest request = getRequestForUpdate(id);
        if (request.getStatus() == status) return request;
        if ((request.getStatus() == RequestStatus.ASSIGNED
                && status == RequestStatus.IN_PROGRESS)
                || (request.getStatus() == RequestStatus.IN_PROGRESS
                && status == RequestStatus.COMPLETED)) {
            request.setStatus(status);
            return requestRepository.save(request);
        }
        throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Invalid request status transition");
    }

    private void applyDetails(
            AssistanceRequest request, CreateAssistanceRequestDto dto) {
        request.setTitle(dto.getTitle());
        request.setDescription(dto.getDescription());
        request.setLocation(dto.getLocation());
        request.setPreferredDate(dto.getPreferredDate());
        request.setCategory(dto.getCategory());
    }

    private AssistanceRequest getRequestForUpdate(UUID id) {
        AssistanceRequest request = requestRepository.findByIdForUpdate(id)
                .orElseThrow(() -> notFound());
        if (request.isDeleted()) {
            throw notFound();
        }
        return request;
    }

    private void validateAssociation(CreateAssistanceRequestDto dto) {
        String name = normalizedAssociationName(dto);
        if ((dto.getAssociationId() == null) != (name == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Association ID and name must be provided together");
        }
    }

    private String normalizedAssociationName(CreateAssistanceRequestDto dto) {
        if (dto.getAssociationName() == null
                || dto.getAssociationName().isBlank()) {
            return null;
        }
        return dto.getAssociationName().trim();
    }

    private String normalizedKey(String key) {
        if (key == null || key.isBlank()) return null;
        return key.trim();
    }

    private void bindCallerIdentityForCreate(
            CreateAssistanceRequestDto dto, AuthenticatedUser caller) {
        if (caller == null) {
            return;
        }
        if (caller.isBeneficiary()) {
            dto.setBeneficiaryKey(caller.userId().toString());
            dto.setAssociationId(null);
            dto.setAssociationName(null);
        } else if (caller.isCoordinator()) {
            if (!caller.associationVerified()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your association must be verified by an administrator before publishing requests");
            }
            if (caller.associationId() == null || caller.associationName() == null
                    || caller.associationName().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Coordinator account has no linked association");
            }
            dto.setAssociationId(caller.associationId());
            dto.setAssociationName(caller.associationName());
            dto.setBeneficiaryKey(null);
        } else if (caller.isAdmin()) {
            if (dto.getAssociationId() == null
                    && (dto.getBeneficiaryKey() == null || dto.getBeneficiaryKey().isBlank())) {
                dto.setBeneficiaryKey(caller.userId().toString());
            }
        }
    }

    private void preserveOwnershipForUpdate(
            AssistanceRequest request,
            CreateAssistanceRequestDto dto,
            AuthenticatedUser caller) {
        if (caller.isAdmin()) {
            if (dto.getAssociationId() == null
                    && (dto.getAssociationName() == null || dto.getAssociationName().isBlank())) {
                dto.setAssociationId(request.getAssociationId());
                dto.setAssociationName(request.getAssociationName());
            }
            if (dto.getBeneficiaryKey() == null || dto.getBeneficiaryKey().isBlank()) {
                dto.setBeneficiaryKey(request.getBeneficiaryKey());
            }
            return;
        }
        dto.setAssociationId(request.getAssociationId());
        dto.setAssociationName(request.getAssociationName());
        dto.setBeneficiaryKey(request.getBeneficiaryKey());
    }

    private void requireCallerOwnsRequest(
            AssistanceRequest request, AuthenticatedUser caller) {
        if (caller.isAdmin()) {
            return;
        }
        if (caller.isCoordinator()) {
            if (!caller.associationVerified()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your association must be verified by an administrator to manage requests");
            }
            if (caller.associationId() == null
                    || !caller.associationId().equals(request.getAssociationId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "This request does not belong to your association");
            }
            return;
        }
        if (caller.isBeneficiary()) {
            if (request.getBeneficiaryKey() == null
                    || !caller.userId().toString().equals(request.getBeneficiaryKey())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only modify your own requests");
            }
            return;
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Insufficient permissions to modify this request");
    }

    private void requireAssociationOwner(
            AssistanceRequest request, UUID associationId) {
        if (request.getAssociationId() == null && associationId == null) {
            return;
        }
        if (request.getAssociationId() == null
                || !request.getAssociationId().equals(associationId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This request does not belong to the selected association");
        }
    }

    private void requireOpen(AssistanceRequest request, String message) {
        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Request not found");
    }
}
