package com.mortgage.pricing.api.dto;

/**
 * Allowed review decisions submitted to {@code POST /api/v1/pricing-exceptions/{id}/decision}.
 */
public enum DecisionType {

    /** Approves the requested discount at the verified {@code expectedVersion}. */
    APPROVED,

    /** Declines the requested discount at the verified {@code expectedVersion}. */
    DECLINED
} // ends: enum
