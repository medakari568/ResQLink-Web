package com.iset.request.repository;

import java.util.UUID;
import java.util.List;
import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.request.entity.AssistanceRequest;
import com.iset.request.enums.RequestCategory;
import com.iset.request.enums.RequestStatus;

public interface AssistanceRequestRepository
        extends JpaRepository<AssistanceRequest, UUID> {
	List<AssistanceRequest> findByStatus(RequestStatus status);
	List<AssistanceRequest> findByStatusAndCategory(
	        RequestStatus status,
	        RequestCategory category
	);

	List<AssistanceRequest> findByStatusAndLocationContainingIgnoreCase(
	        RequestStatus status,
	        String location
	);

	List<AssistanceRequest> findByStatusAndPreferredDate(
	        RequestStatus status,
	        LocalDate preferredDate
	);
}