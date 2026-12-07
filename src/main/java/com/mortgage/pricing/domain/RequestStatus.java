package com.mortgage.pricing.domain;

/**
 * Lifecycle state of a {@link PricingExceptionRequest}.
 */
public enum RequestStatus {

    /** Initial state while awaiting review; may be revised by an RM or decided by a Reviewer. */
    PENDING,

    /** Terminal approved state; immutable and exposed to downstream mortgage application lookups. */
    APPROVED,

    /** Terminal declined state; immutable and excluded from approved discount lookups. */
    DECLINED
} // ends: enum
