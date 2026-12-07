package com.mortgage.pricing.exception;

/**
 * Domain exception mapped to HTTP {@code 404 Not Found} when a requested entity or approved discount is absent.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Constructs a new {@code ResourceNotFoundException}.
     *
     * @param message descriptive lookup failure detail
     */
    public ResourceNotFoundException(String message) {
        super(message);
    } // ends: constructor
} // ends: class
