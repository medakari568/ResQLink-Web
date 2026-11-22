package com.iset.offer.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.offer.entity.UserNotification;

public interface UserNotificationRepository
        extends JpaRepository<UserNotification, UUID> {

    List<UserNotification> findByRecipientKeyOrderByCreatedAtDesc(String recipientKey);

    Optional<UserNotification> findByIdAndRecipientKey(UUID id, String recipientKey);

    List<UserNotification> findByRecipientKeyAndReadFalse(String recipientKey);
}
