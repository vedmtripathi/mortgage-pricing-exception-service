package com.mortgage.pricing.api.dto;

import com.mortgage.pricing.domain.PricingExceptionRequest;
import com.mortgage.pricing.domain.RequestStatus;
import java.time.Instant;

/**
 * API representation of a pricing exception request and its decision state.
 *
 * @param id request UUID
 * @param applicationId target mortgage application ID
 * @param requestedDiscountBps requested discount in basis points
 * @param reason business justification
 * @param status current lifecycle status
 * @param version business version number
 * @param createdBy creating RM user ID
 * @param createdAt creation timestamp
 * @param updatedAt last modification timestamp
 * @param decidedBy deciding reviewer user ID (null while {@code PENDING})
 * @param decidedAt decision timestamp (null while {@code PENDING})
 * @param decisionComment reviewer comment (null while {@code PENDING})
 */
public record PricingExceptionResponse(
        String id,
        String applicationId,
        int requestedDiscountBps,
        String reason,
        RequestStatus status,
        int version,
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        String decidedBy,
        Instant decidedAt,
        String decisionComment
) {

    /**
     * Maps a persisted {@link PricingExceptionRequest} entity to an API response DTO.
     *
     * @param entity persisted request entity
     * @return mapped response record
     */
    public static PricingExceptionResponse from(PricingExceptionRequest entity) {
        return new PricingExceptionResponse(
                entity.getId(),
                entity.getApplicationId(),
                entity.getRequestedDiscountBps(),
                entity.getReason(),
                entity.getStatus(),
                entity.getVersion(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getDecidedBy(),
                entity.getDecidedAt(),
                entity.getDecisionComment()
        );
    } // ends: from
} // ends: record
