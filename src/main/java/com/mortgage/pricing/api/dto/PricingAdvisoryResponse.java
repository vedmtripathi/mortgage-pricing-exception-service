package com.mortgage.pricing.api.dto;

/**
 * Read-only, policy-grounded advisory assessment for a pricing exception request.
 *
 * @param requestId evaluated request ID
 * @param applicationId target mortgage application ID
 * @param requestedDiscountBps requested discount in basis points
 * @param baseRateBps application's standard base rate in basis points
 * @param effectiveRateBps calculated net interest rate ({@code baseRateBps - requestedDiscountBps})
 * @param policyBand deterministic policy risk/margin band
 * @param recommendation advisory recommendation label
 * @param rationale human-readable explanation citing base rate, effective rate, and precedent
 * @param precedentRequestId closest historical decided request ID, if available
 * @param advisoryOnly always {@code true} (does not mutate request state)
 * @param requiresHumanReviewer always {@code true} (human Reviewer sign-off required)
 */
public record PricingAdvisoryResponse(
        String requestId,
        String applicationId,
        int requestedDiscountBps,
        int baseRateBps,
        int effectiveRateBps,
        String policyBand,
        String recommendation,
        String rationale,
        String precedentRequestId,
        boolean advisoryOnly,
        boolean requiresHumanReviewer
) {
} // ends: record
