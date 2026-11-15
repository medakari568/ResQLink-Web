
package com.iset.offer.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.offer.entity.Intervention;

public interface InterventionRepository
        extends JpaRepository<Intervention, UUID> {

    Optional<Intervention> findByOfferId(UUID offerId);

    List<Intervention> findByRequestId(UUID requestId);

    List<Intervention> findByVolunteerName(String volunteerName);
}
