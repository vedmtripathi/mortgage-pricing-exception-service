package com.mortgage.pricing.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating a new pricing exception request.
 *
 * @param applicationId existing mortgage application identifier
 * @param requestedDiscountBps requested rate discount in basis points (1..maxDiscountBps)
 * @param reason non-blank business justification
 */
public record CreatePricingExceptionRequest(
        @NotBlank(message = "applicationId must not be blank")
        String applicationId,

        @NotNull(message = "requestedDiscountBps is required")
        @Min(value = 1, message = "requestedDiscountBps must be at least 1")
        Integer requestedDiscountBps,

        @NotBlank(message = "reason must not be blank")
        @Size(max = 1000, message = "reason must not exceed 1000 characters")
        String reason
) {
} // ends: record
