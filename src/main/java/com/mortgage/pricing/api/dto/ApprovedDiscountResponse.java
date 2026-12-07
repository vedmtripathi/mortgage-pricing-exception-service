package com.mortgage.pricing.api.dto;

import java.time.Instant;

/**
 * Downstream mortgage workflow payload describing an active approved pricing discount.
 *
 * @param applicationId mortgage application ID
 * @param approvedDiscountBps approved interest-rate discount in basis points
 * @param requestId ID of the approved pricing exception request
 * @param approvedAt timestamp when approval occurred
 * @param decidedBy user ID of the approving reviewer
 */
public record ApprovedDiscountResponse(
        String applicationId,
        int approvedDiscountBps,
        String requestId,
        Instant approvedAt,
        String decidedBy
) {
} // ends: record
