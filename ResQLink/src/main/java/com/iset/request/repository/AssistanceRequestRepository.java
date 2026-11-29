package com.iset.request.repository;

import java.util.UUID;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.iset.request.entity.AssistanceRequest;
import com.iset.request.enums.RequestCategory;
import com.iset.request.enums.RequestStatus;

public interface AssistanceRequestRepository
        extends JpaRepository<AssistanceRequest, UUID> {
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select request from AssistanceRequest request where request.id = :id")
	Optional<AssistanceRequest> findByIdForUpdate(@Param("id") UUID id);

	List<AssistanceRequest> findByStatus(RequestStatus status);
	List<AssistanceRequest> findAllByDeletedFalse();
	List<AssistanceRequest> findByBeneficiaryKeyAndDeletedFalse(String beneficiaryKey);
	List<AssistanceRequest> findByAssociationIdAndDeletedFalse(UUID associationId);
	List<AssistanceRequest> findByStatusAndDeletedFalse(RequestStatus status);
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