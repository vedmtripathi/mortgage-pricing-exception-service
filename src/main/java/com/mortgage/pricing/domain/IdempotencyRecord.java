package com.mortgage.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * JPA entity persisting idempotency keys, canonical payload SHA-256 hashes, and cached responses.
 */
@Entity
@Table(name = "idempotency_records")
public class IdempotencyRecord {

    @Id
    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "request_id", nullable = false, length = 36)
    private String requestId;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "response_body", nullable = false, columnDefinition = "TEXT")
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Default constructor required by JPA. */
    protected IdempotencyRecord() {
    } // ends: constructor

    /**
     * Creates a new idempotency record for a completed creation request.
     *
     * @param idempotencyKey normalized client key
     * @param requestHash SHA-256 hex digest of the canonical payload
     * @param requestId created pricing exception request ID
     * @param responseStatus HTTP status code (201)
     * @param responseBody serialized JSON response body
     * @param createdAt record creation timestamp
     */
    public IdempotencyRecord(
            String idempotencyKey,
            String requestHash,
            String requestId,
            int responseStatus,
            String responseBody,
            Instant createdAt) {
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.requestId = requestId;
        this.responseStatus = responseStatus;
        this.responseBody = responseBody;
        this.createdAt = createdAt;
    } // ends: constructor

    /** @return client-supplied idempotency key */
    public String getIdempotencyKey() {
        return idempotencyKey;
    } // ends: getIdempotencyKey

    /** @return SHA-256 hash of canonical creation payload */
    public String getRequestHash() {
        return requestHash;
    } // ends: getRequestHash

    /** @return created pricing exception request ID */
    public String getRequestId() {
        return requestId;
    } // ends: getRequestId

    /** @return stored HTTP response status code */
    public int getResponseStatus() {
        return responseStatus;
    } // ends: getResponseStatus

    /** @return stored JSON response body */
    public String getResponseBody() {
        return responseBody;
    } // ends: getResponseBody

    /** @return timestamp when the record was persisted */
    public Instant getCreatedAt() {
        return createdAt;
    } // ends: getCreatedAt
} // ends: class
