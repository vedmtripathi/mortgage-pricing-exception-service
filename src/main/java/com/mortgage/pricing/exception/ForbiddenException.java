package com.mortgage.pricing.exception;

/**
 * Domain exception mapped to HTTP {@code 403 Forbidden} when an authenticated user lacks the required role.
 */
public class ForbiddenException extends RuntimeException {

    /**
     * Constructs a new {@code ForbiddenException}.
     *
     * @param message descriptive authorization failure detail
     */
    public ForbiddenException(String message) {
        super(message);
    } // ends: constructor
} // ends: class
