
package com.iset.offer.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.iset.offer.entity.Intervention;

public interface InterventionRepository
        extends JpaRepository<Intervention, UUID> {

    Optional<Intervention> findByOfferId(UUID offerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select intervention from Intervention intervention where intervention.id = :id")
    Optional<Intervention> findByIdForUpdate(@Param("id") UUID id);

    List<Intervention> findByRequestId(UUID requestId);

    List<Intervention> findByVolunteerName(String volunteerName);

    List<Intervention> findByVolunteerKeyOrderByCreatedAtDesc(String volunteerKey);

    List<Intervention> findByAssociationId(UUID associationId);

    Optional<Intervention> findByIdAndVolunteerKey(UUID id, String volunteerKey);
}
