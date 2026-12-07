package com.mortgage.pricing.exception;

/**
 * Domain exception mapped to HTTP {@code 409 Conflict} for idempotency mismatches,
 * stale versions, terminal immutability violations, and duplicate approvals.
 */
public class ConflictException extends RuntimeException {

    /**
     * Constructs a new {@code ConflictException}.
     *
     * @param message descriptive conflict detail
     */
    public ConflictException(String message) {
        super(message);
    } // ends: constructor
} // ends: class
