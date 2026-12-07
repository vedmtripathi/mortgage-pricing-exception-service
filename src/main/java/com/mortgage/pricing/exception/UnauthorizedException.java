package com.mortgage.pricing.exception;

/**
 * Domain exception mapped to HTTP {@code 401 Unauthorized} when {@code X-User-Id} is missing or unknown.
 */
public class UnauthorizedException extends RuntimeException {

    /**
     * Constructs a new {@code UnauthorizedException}.
     *
     * @param message descriptive authentication failure detail
     */
    public UnauthorizedException(String message) {
        super(message);
    } // ends: constructor
} // ends: class
