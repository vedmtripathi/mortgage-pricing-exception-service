package com.mortgage.pricing.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for revising a {@code PENDING} pricing exception request.
 *
 * @param requestedDiscountBps updated discount in basis points
 * @param reason optional replacement justification
 * @param expectedVersion optional optimistic version check (may also be supplied via {@code If-Match})
 */
public record RevisePricingExceptionRequest(
        @NotNull(message = "requestedDiscountBps is required")
        @Min(value = 1, message = "requestedDiscountBps must be at least 1")
        Integer requestedDiscountBps,

        @Size(max = 1000, message = "reason must not exceed 1000 characters")
        String reason,

        Integer expectedVersion
) {
} // ends: record
