package com.mortgage.pricing.exception;

/**
 * Domain exception mapped to HTTP {@code 400 Bad Request} when input headers, versions, or parameters are invalid.
 */
public class BadRequestException extends RuntimeException {

    /**
     * Constructs a new {@code BadRequestException}.
     *
     * @param message descriptive error detail
     */
    public BadRequestException(String message) {
        super(message);
    } // ends: constructor
} // ends: class
