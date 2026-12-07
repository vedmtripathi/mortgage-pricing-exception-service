package com.mortgage.pricing.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for recording a Reviewer's final {@code APPROVED} or {@code DECLINED} decision.
 *
 * @param decision target decision outcome
 * @param expectedVersion version inspected by the reviewer (or passed via {@code If-Match})
 * @param comment optional reviewer rationale
 */
public record DecisionRequest(
        @NotNull(message = "decision is required (APPROVED or DECLINED)")
        DecisionType decision,

        Integer expectedVersion,

        @Size(max = 1000, message = "comment must not exceed 1000 characters")
        String comment
) {
} // ends: record
