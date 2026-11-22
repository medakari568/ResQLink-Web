package com.iset.offer.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.iset.offer.dto.SendMessageRequest;
import com.iset.offer.entity.ConversationMessage;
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
            @RequestParam String participantKey) {
        return ResponseEntity.ok(
                conversationService.getMessages(interventionId, participantKey));
    }

    @PostMapping("/intervention/{interventionId}")
    public ResponseEntity<ConversationMessage> send(
            @PathVariable UUID interventionId,
            @RequestParam String participantKey,
            @Valid @RequestBody SendMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                conversationService.send(interventionId, participantKey, request));
    }
}
