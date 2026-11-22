package com.iset.offer.dto;

public record AssociationStatistics(
        int totalRequests,
        int completedRequests,
        int pendingRequests,
        int ongoingInterventions,
        int volunteersInvolved) {
}
