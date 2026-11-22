package com.iset.offer.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.SendMessageRequest;
import com.iset.offer.entity.ConversationMessage;
import com.iset.offer.entity.Intervention;
import com.iset.offer.repository.ConversationMessageRepository;
import com.iset.offer.repository.InterventionRepository;

@Service
public class ConversationService {

    private final ConversationMessageRepository messageRepository;
    private final InterventionRepository interventionRepository;
    private final UserNotificationService notificationService;

    public ConversationService(
            ConversationMessageRepository messageRepository,
            InterventionRepository interventionRepository,
            UserNotificationService notificationService) {
        this.messageRepository = messageRepository;
        this.interventionRepository = interventionRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<ConversationMessage> getMessages(
            UUID interventionId, String participantKey) {
        Intervention intervention = getIntervention(interventionId);
        requireParticipant(intervention, participantKey);
        return messageRepository.findByInterventionIdOrderBySentAtAsc(interventionId);
    }

    @Transactional
    public ConversationMessage send(
            UUID interventionId, String participantKey, SendMessageRequest request) {
        Intervention intervention = getIntervention(interventionId);
        String senderKey = requireParticipant(intervention, participantKey);
        boolean beneficiary = senderKey.equals(intervention.getBeneficiaryKey());
        String senderRole = beneficiary ? "BENEFICIARY" : "VOLUNTEER";
        String recipientKey = beneficiary
                ? intervention.getVolunteerKey()
                : intervention.getBeneficiaryKey();
        if (recipientKey == null || recipientKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The other participant cannot access this conversation");
        }

        ConversationMessage message = new ConversationMessage();
        message.setInterventionId(interventionId);
        message.setSenderKey(senderKey);
        message.setSenderRole(senderRole);
        message.setRecipientKey(recipientKey);
        message.setBody(request.getBody().trim());
        ConversationMessage saved = messageRepository.save(message);
        notificationService.notify(
                recipientKey,
                beneficiary ? "VOLUNTEER" : "BENEFICIARY",
                "NEW_MESSAGE",
                "New message",
                "You received a new message about an intervention.",
                intervention.getRequestId(),
                interventionId);
        return saved;
    }

    private Intervention getIntervention(UUID id) {
        return interventionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Intervention not found"));
    }

    private String requireParticipant(Intervention intervention, String key) {
        if (key == null || key.isBlank() || key.length() > 36) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A valid participant key is required");
        }
        String normalized = key.trim();
        if (normalized.equals(intervention.getBeneficiaryKey())
                || normalized.equals(intervention.getVolunteerKey())) {
            return normalized;
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only participants assigned to this intervention can access its conversation");
    }
}
