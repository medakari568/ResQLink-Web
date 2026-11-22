package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.entity.UserNotification;
import com.iset.offer.security.AuthenticatedUser;
import com.iset.offer.service.UserNotificationService;

@RestController
@RequestMapping("/api/notifications")
public class UserNotificationController {

    private final UserNotificationService service;

    public UserNotificationController(UserNotificationService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<UserNotification>> list(
            @RequestParam(required = false) String recipientKey,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(
                service.findForRecipient(resolveRecipientKey(recipientKey, caller)));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<UserNotification> markRead(
            @PathVariable UUID id,
            @RequestParam(required = false) String recipientKey,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(
                service.markRead(id, resolveRecipientKey(recipientKey, caller)));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllRead(
            @RequestParam(required = false) String recipientKey,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        service.markAllRead(resolveRecipientKey(recipientKey, caller));
        return ResponseEntity.noContent().build();
    }

    private String resolveRecipientKey(String recipientKey, AuthenticatedUser caller) {
        if (caller == null) {
            return recipientKey;
        }
        String callerKey = caller.userId().toString();
        if (caller.isAdmin()) {
            return recipientKey != null && !recipientKey.isBlank()
                    ? recipientKey.trim()
                    : callerKey;
        }
        if (recipientKey != null && !recipientKey.isBlank()
                && !recipientKey.trim().equals(callerKey)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only access your own notifications");
        }
        return callerKey;
    }
}
