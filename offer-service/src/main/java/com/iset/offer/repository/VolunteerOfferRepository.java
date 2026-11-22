package com.iset.offer.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.offer.entity.VolunteerOffer;

public interface VolunteerOfferRepository
        extends JpaRepository<VolunteerOffer, UUID> {

    List<VolunteerOffer> findByRequestId(UUID requestId);

    List<VolunteerOffer> findByVolunteerKey(String volunteerKey);
}