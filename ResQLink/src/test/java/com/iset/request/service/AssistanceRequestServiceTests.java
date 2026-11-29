package com.iset.request.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.iset.request.dto.CreateAssistanceRequestDto;
import com.iset.request.entity.AssistanceRequest;
import com.iset.request.enums.RequestCategory;
import com.iset.request.enums.RequestStatus;
import com.iset.request.repository.AssistanceRequestRepository;
import com.iset.request.security.AuthenticatedUser;

@ExtendWith(MockitoExtension.class)
class AssistanceRequestServiceTests {

    @Mock
    private AssistanceRequestRepository requestRepository;

    private AssistanceRequestService service;

    @BeforeEach
    void setUp() {
        service = new AssistanceRequestService(requestRepository);
    }

    private CreateAssistanceRequestDto validDto() {
        CreateAssistanceRequestDto dto = new CreateAssistanceRequestDto();
        dto.setTitle("Grocery bundle");
        dto.setDescription("Need essential groceries for this week.");
        dto.setLocation("Ariana");
        dto.setPreferredDate(LocalDate.now().plusDays(2));
        dto.setCategory(RequestCategory.GROCERIES);
        return dto;
    }

    private AuthenticatedUser beneficiaryUser(UUID userId, String email) {
        return new AuthenticatedUser(userId, email, "Beneficiary User", "BENEFICIARY", "ACTIVE", null, null, false);
    }

    private AuthenticatedUser coordinatorUser(UUID userId, UUID assocId, String assocName, boolean verified) {
        return new AuthenticatedUser(userId, "coord@resqlink.tn", "Coord User", "COORDINATOR", "ACTIVE", assocId, assocName, verified);
    }

    @Test
    void beneficiaryCreateBindsCallerKeyAndClearsAssociation() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser beneficiary = beneficiaryUser(userId, "beneficiary@resqlink.tn");
        CreateAssistanceRequestDto dto = validDto();
        dto.setAssociationId(UUID.randomUUID());
        dto.setAssociationName("Spoofed");

        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        AssistanceRequest saved = service.createRequest(dto, beneficiary);

        assertEquals(userId.toString(), saved.getBeneficiaryKey());
        assertNull(saved.getAssociationId());
        assertNull(saved.getAssociationName());
    }

    @Test
    void unverifiedCoordinatorCannotCreateAssociationRequest() {
        AuthenticatedUser pendingCoord = coordinatorUser(UUID.randomUUID(), UUID.randomUUID(), "Espoir", false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.createRequest(validDto(), pendingCoord));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void verifiedCoordinatorBindsAssociationOnCreateAndGetMine() {
        UUID userId = UUID.randomUUID();
        UUID assocId = UUID.randomUUID();
        AuthenticatedUser coord = coordinatorUser(userId, assocId, "Croissant Rouge", true);

        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        AssistanceRequest saved = service.createRequest(validDto(), coord);

        assertEquals(assocId, saved.getAssociationId());
        assertEquals("Croissant Rouge", saved.getAssociationName());
        assertNull(saved.getBeneficiaryKey());

        when(requestRepository.findByAssociationIdAndDeletedFalse(assocId)).thenReturn(List.of(saved));
        List<AssistanceRequest> mine = service.getMyRequests(coord);
        assertEquals(1, mine.size());
    }

    @Test
    void beneficiaryGetMyRequestsQueriesByUserId() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser beneficiary = beneficiaryUser(userId, "beneficiary@resqlink.tn");
        AssistanceRequest req = new AssistanceRequest();
        req.setBeneficiaryKey(userId.toString());

        when(requestRepository.findByBeneficiaryKeyAndDeletedFalse(userId.toString()))
                .thenReturn(List.of(req));

        List<AssistanceRequest> mine = service.getMyRequests(beneficiary);
        assertEquals(1, mine.size());
        verify(requestRepository).findByBeneficiaryKeyAndDeletedFalse(userId.toString());
    }

    @Test
    void updateRejectsNonOwnerAndNonOpenRequest() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        UUID reqId = UUID.randomUUID();

        AssistanceRequest existing = new AssistanceRequest();
        existing.setStatus(RequestStatus.OPEN);
        existing.setBeneficiaryKey(ownerId.toString());

        AuthenticatedUser stranger = beneficiaryUser(otherId, "other@resqlink.tn");
        AuthenticatedUser owner = beneficiaryUser(ownerId, "owner@resqlink.tn");

        when(requestRepository.findByIdForUpdate(reqId)).thenReturn(Optional.of(existing));

        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> service.updateRequest(reqId, validDto(), stranger));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        existing.setStatus(RequestStatus.ASSIGNED);
        ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
                () -> service.updateRequest(reqId, validDto(), owner));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
    }

    @Test
    void assignProgressAndModerateRemoveFollowLifecycleRules() {
        UUID reqId = UUID.randomUUID();
        AssistanceRequest req = new AssistanceRequest();
        req.setStatus(RequestStatus.OPEN);

        when(requestRepository.findByIdForUpdate(reqId)).thenReturn(Optional.of(req));
        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(RequestStatus.ASSIGNED, service.assignRequest(reqId).getStatus());
        assertEquals(RequestStatus.IN_PROGRESS, service.updateProgressStatus(reqId, RequestStatus.IN_PROGRESS).getStatus());
        assertEquals(RequestStatus.COMPLETED, service.updateProgressStatus(reqId, RequestStatus.COMPLETED).getStatus());

        AssistanceRequest openReq = new AssistanceRequest();
        openReq.setStatus(RequestStatus.OPEN);
        UUID openId = UUID.randomUUID();
        when(requestRepository.findByIdForUpdate(openId)).thenReturn(Optional.of(openReq));

        AssistanceRequest removed = service.moderateRemoveRequest(openId);
        assertTrue(removed.isDeleted());
        assertEquals(RequestStatus.CANCELLED, removed.getStatus());
    }
}
