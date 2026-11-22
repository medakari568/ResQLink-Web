package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.offer.dto.SendMessageRequest;
import com.iset.offer.entity.ConversationMessage;
import com.iset.offer.security.AuthenticatedUser;
import com.iset.offer.service.ConversationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/messages")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping("/intervention/{interventionId}")
    public ResponseEntity<List<ConversationMessage>> getMessages(
            @PathVariable UUID interventionId,
            @RequestParam(required = false) String participantKey,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(
                conversationService.getMessages(
                        interventionId, resolveParticipantKey(participantKey, caller)));
    }

    @PostMapping("/intervention/{interventionId}")
    public ResponseEntity<ConversationMessage> send(
            @PathVariable UUID interventionId,
            @RequestParam(required = false) String participantKey,
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                conversationService.send(
                        interventionId, resolveParticipantKey(participantKey, caller), request));
    }

    private String resolveParticipantKey(String participantKey, AuthenticatedUser caller) {
        if (caller == null) {
            return participantKey;
        }
        String callerKey = caller.userId().toString();
        if (caller.isAdmin()) {
            return participantKey != null && !participantKey.isBlank()
                    ? participantKey.trim()
                    : callerKey;
        }
        if (participantKey != null && !participantKey.isBlank()
                && !participantKey.trim().equals(callerKey)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Participant key does not match authenticated user");
        }
        return callerKey;
    }
}
