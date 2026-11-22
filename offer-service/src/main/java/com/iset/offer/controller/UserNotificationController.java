package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.iset.offer.entity.UserNotification;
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
            @RequestParam String recipientKey) {
        return ResponseEntity.ok(service.findForRecipient(recipientKey));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<UserNotification> markRead(
            @PathVariable UUID id,
            @RequestParam String recipientKey) {
        return ResponseEntity.ok(service.markRead(id, recipientKey));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllRead(
            @RequestParam String recipientKey) {
        service.markAllRead(recipientKey);
        return ResponseEntity.noContent().build();
    }
}
