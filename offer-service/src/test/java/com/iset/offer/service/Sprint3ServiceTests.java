package com.iset.offer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.AssociationRequestSnapshot;
import com.iset.offer.dto.SendMessageRequest;
import com.iset.offer.entity.ConversationMessage;
import com.iset.offer.entity.Intervention;
import com.iset.offer.entity.UserNotification;
import com.iset.offer.enums.InterventionStatus;
import com.iset.offer.repository.ConversationMessageRepository;
import com.iset.offer.repository.InterventionRepository;
import com.iset.offer.repository.UserNotificationRepository;

class Sprint3ServiceTests {

    @Test
    void associationStatisticsUseOnlyRequestsAndInterventionsForAssociation() {
        UUID associationId = UUID.randomUUID();
        RestTemplate restTemplate = org.mockito.Mockito.mock(RestTemplate.class);
        InterventionRepository interventions =
                org.mockito.Mockito.mock(InterventionRepository.class);
        AssociationRequestSnapshot open = request("OPEN");
        AssociationRequestSnapshot assigned = request("ASSIGNED");
        AssociationRequestSnapshot completed = request("COMPLETED");
        when(restTemplate.getForObject(anyString(), eq(AssociationRequestSnapshot[].class)))
                .thenReturn(new AssociationRequestSnapshot[] { open, assigned, completed });

        Intervention inProgress = intervention(InterventionStatus.IN_PROGRESS, "volunteer-a");
        Intervention completedIntervention = intervention(InterventionStatus.COMPLETED, "volunteer-b");
        Intervention sameVolunteer = intervention(InterventionStatus.PENDING, "volunteer-a");
        when(interventions.findByAssociationId(associationId))
                .thenReturn(List.of(inProgress, completedIntervention, sameVolunteer));

        var stats = new AssociationStatisticsService(
                restTemplate, interventions, "http://request-service")
                .getStatistics(associationId);

        assertEquals(3, stats.totalRequests());
        assertEquals(1, stats.completedRequests());
        assertEquals(2, stats.pendingRequests());
        assertEquals(1, stats.ongoingInterventions());
        assertEquals(2, stats.volunteersInvolved());
    }

    @Test
    void conversationRejectsNonParticipants() {
        UUID interventionId = UUID.randomUUID();
        Intervention intervention = new Intervention();
        intervention.setBeneficiaryKey("beneficiary-key");
        intervention.setVolunteerKey("volunteer-key");
        InterventionRepository interventions =
                org.mockito.Mockito.mock(InterventionRepository.class);
        when(interventions.findById(interventionId)).thenReturn(Optional.of(intervention));

        ConversationService service = new ConversationService(
                org.mockito.Mockito.mock(ConversationMessageRepository.class),
                interventions,
                org.mockito.Mockito.mock(UserNotificationService.class));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.getMessages(interventionId, "outsider-key"));

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void conversationSendNotifiesTheOtherParticipant() {
        UUID interventionId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        Intervention intervention = new Intervention();
        intervention.setRequestId(requestId);
        intervention.setBeneficiaryKey("beneficiary-key");
        intervention.setVolunteerKey("volunteer-key");
        InterventionRepository interventions =
                org.mockito.Mockito.mock(InterventionRepository.class);
        ConversationMessageRepository messages =
                org.mockito.Mockito.mock(ConversationMessageRepository.class);
        UserNotificationService notifications =
                org.mockito.Mockito.mock(UserNotificationService.class);
        when(interventions.findById(interventionId)).thenReturn(Optional.of(intervention));
        when(messages.save(any(ConversationMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        SendMessageRequest request = new SendMessageRequest();
        request.setBody("  I will arrive at 10.  ");

        ConversationMessage sent = new ConversationService(
                messages, interventions, notifications)
                .send(interventionId, "beneficiary-key", request);

        assertEquals("I will arrive at 10.", sent.getBody());
        assertEquals("BENEFICIARY", sent.getSenderRole());
        assertEquals("volunteer-key", sent.getRecipientKey());
        verify(notifications).notify(
                eq("volunteer-key"),
                eq("VOLUNTEER"),
                eq("NEW_MESSAGE"),
                anyString(),
                anyString(),
                eq(requestId),
                eq(interventionId));
    }

    @Test
    void notificationCanOnlyBeMarkedReadByItsRecipient() {
        UUID id = UUID.randomUUID();
        UserNotification notification = new UserNotification();
        notification.setRecipientKey("owner-key");
        UserNotificationRepository repository =
                org.mockito.Mockito.mock(UserNotificationRepository.class);
        when(repository.findByIdAndRecipientKey(id, "owner-key"))
                .thenReturn(Optional.of(notification));
        when(repository.findByIdAndRecipientKey(id, "other-key"))
                .thenReturn(Optional.empty());
        when(repository.save(any(UserNotification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        UserNotificationService service = new UserNotificationService(repository);

        service.markRead(id, "owner-key");
        assertEquals(true, notification.isRead());
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.markRead(id, "other-key"));
        assertEquals(404, error.getStatusCode().value());
    }

    private AssociationRequestSnapshot request(String status) {
        AssociationRequestSnapshot request = new AssociationRequestSnapshot();
        request.setStatus(status);
        return request;
    }

    private Intervention intervention(InterventionStatus status, String volunteerKey) {
        Intervention intervention = new Intervention();
        intervention.setStatus(status);
        intervention.setVolunteerKey(volunteerKey);
        return intervention;
    }
}
