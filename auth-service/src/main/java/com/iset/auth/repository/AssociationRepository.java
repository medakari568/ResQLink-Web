package com.iset.auth.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.auth.entity.Association;
import com.iset.auth.enums.VerificationStatus;

public interface AssociationRepository extends JpaRepository<Association, UUID> {

    List<Association> findAllByOrderByCreatedAtDesc();

    List<Association> findByVerificationStatusOrderByCreatedAtDesc(VerificationStatus status);

    Optional<Association> findByNameIgnoreCase(String name);
}
