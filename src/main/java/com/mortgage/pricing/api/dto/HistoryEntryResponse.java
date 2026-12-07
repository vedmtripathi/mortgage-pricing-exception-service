package com.mortgage.pricing.api.dto;

import com.mortgage.pricing.domain.HistoryEventType;
import com.mortgage.pricing.domain.PricingExceptionHistory;
import com.mortgage.pricing.domain.UserRole;
import java.time.Instant;

/**
 * API representation of an append-only audit trail event for a pricing exception request.
 *
 * @param id history row identifier
 * @param requestId parent pricing exception request ID
 * @param eventType transition event type
 * @param actorId user ID who performed the action
 * @param actorRole role of the actor at the time of action
 * @param timestamp event occurrence timestamp
 * @param version request version after the event
 * @param discountBps discount in basis points at the time of event
 * @param notes justification or decision comment
 */
public record HistoryEntryResponse(
        Long id,
        String requestId,
        HistoryEventType eventType,
        String actorId,
        UserRole actorRole,
        Instant timestamp,
        int version,
        int discountBps,
        String notes
) {

    /**
     * Maps a persisted {@link PricingExceptionHistory} entity to a response DTO.
     *
     * @param entity persisted history entity
     * @return mapped history entry record
     */
    public static HistoryEntryResponse from(PricingExceptionHistory entity) {
        return new HistoryEntryResponse(
                entity.getId(),
                entity.getRequestId(),
                entity.getEventType(),
                entity.getActorId(),
                entity.getActorRole(),
                entity.getOccurredAt(),
                entity.getVersion(),
                entity.getDiscountBps(),
                entity.getNotes()
        );
    } // ends: from
} // ends: record
