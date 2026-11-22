package com.iset.offer.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.entity.UserNotification;
import com.iset.offer.repository.UserNotificationRepository;

@Service
public class UserNotificationService {

    private final UserNotificationRepository repository;

    public UserNotificationService(UserNotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void notify(
            String recipientKey,
            String recipientRole,
            String eventType,
            String title,
            String message,
            UUID requestId,
            UUID interventionId) {
        if (recipientKey == null || recipientKey.isBlank()) return;
        UserNotification notification = new UserNotification();
        notification.setRecipientKey(recipientKey.trim());
        notification.setRecipientRole(recipientRole);
        notification.setEventType(eventType);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRequestId(requestId);
        notification.setInterventionId(interventionId);
        repository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<UserNotification> findForRecipient(String recipientKey) {
        requireKey(recipientKey);
        return repository.findByRecipientKeyOrderByCreatedAtDesc(recipientKey.trim());
    }

    @Transactional
    public UserNotification markRead(UUID id, String recipientKey) {
        UserNotification notification = repository
                .findByIdAndRecipientKey(id, requireKey(recipientKey))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Notification not found"));
        notification.setRead(true);
        return repository.save(notification);
    }

    @Transactional
    public void markAllRead(String recipientKey) {
        repository.findByRecipientKeyAndReadFalse(requireKey(recipientKey))
                .forEach(notification -> notification.setRead(true));
    }

    private String requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > 36) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A valid recipient key is required");
        }
        return key.trim();
    }
}
