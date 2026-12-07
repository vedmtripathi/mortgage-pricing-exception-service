package com.mortgage.pricing.domain;

/**
 * Event types recorded in the append-only {@code pricing_exception_history} audit log.
 */
public enum HistoryEventType {

    /** Initial creation of a pricing exception request at version 1. */
    CREATED,

    /** Revision of a {@code PENDING} request by an RM, incrementing its version. */
    REVISED,

    /** Final approval decision recorded by a Reviewer. */
    APPROVED,

    /** Final decline decision recorded by a Reviewer. */
    DECLINED
} // ends: enum
