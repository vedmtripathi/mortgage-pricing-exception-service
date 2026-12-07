package com.mortgage.pricing.domain;

/**
 * Defines internal authorization roles mapped to seeded users via the {@code X-User-Id} header.
 */
public enum UserRole {

    /** Relationship Manager: may create requests and revise requests while {@code PENDING}. */
    RM,

    /** Authorised Reviewer: may approve or decline {@code PENDING} requests with version validation. */
    REVIEWER,

    /** General internal user: read-only access to requests, history, advisory, and approved discounts. */
    INTERNAL
} // ends: enum
