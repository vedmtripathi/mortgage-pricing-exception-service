package com.mortgage.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * JPA aggregate entity representing a mortgage interest-rate pricing exception request.
 * Uses business {@code version} for explicit optimistic review checks and {@code lockVersion} for JPA concurrency.
 */
@Entity
@Table(name = "pricing_exception_requests")
public class PricingExceptionRequest {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "application_id", nullable = false, length = 64)
    private String applicationId;

    @Column(name = "requested_discount_bps", nullable = false)
    private int requestedDiscountBps;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RequestStatus status;

    @Column(name = "version", nullable = false)
    private int version;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "decided_by", length = 64)
    private String decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_comment", length = 1000)
    private String decisionComment;

    /** Default constructor required by JPA. */
    protected PricingExceptionRequest() {
    } // ends: constructor

    /**
     * Initializes a new {@code PENDING} pricing exception request at business {@code version = 1}.
     *
     * @param id generated UUID string
     * @param applicationId target mortgage application ID
     * @param requestedDiscountBps discount requested in basis points
     * @param reason business justification
     * @param createdBy creating RM user ID
     * @param now creation timestamp
     */
    public PricingExceptionRequest(
            String id,
            String applicationId,
            int requestedDiscountBps,
            String reason,
            String createdBy,
            Instant now) {
        this.id = id;
        this.applicationId = applicationId;
        this.requestedDiscountBps = requestedDiscountBps;
        this.reason = reason;
        this.status = RequestStatus.PENDING;
        this.version = 1;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    } // ends: constructor

    /**
     * Applies an RM revision to a {@code PENDING} request and increments the business {@code version}.
     *
     * @param newDiscountBps updated discount in basis points
     * @param newReason optional replacement reason (ignored when {@code null})
     * @param now revision timestamp
     */
    public void revise(int newDiscountBps, String newReason, Instant now) {
        // Update discount and optional reason, then bump version to invalidate stale reviewer views
        this.requestedDiscountBps = newDiscountBps;
        if (newReason != null) {
            this.reason = newReason;
        } // ends: if
        this.version += 1;
        this.updatedAt = now;
    } // ends: revise

    /**
     * Finalizes the request with a terminal {@code APPROVED} or {@code DECLINED} decision.
     *
     * @param decision terminal status
     * @param decidedBy reviewer user ID
     * @param comment decision rationale
     * @param now decision timestamp
     */
    public void decide(RequestStatus decision, String decidedBy, String comment, Instant now) {
        // Transition to terminal immutable state and record decision audit metadata
        this.status = decision;
        this.decidedBy = decidedBy;
        this.decidedAt = now;
        this.decisionComment = comment;
        this.updatedAt = now;
    } // ends: decide

    /** @return request UUID */
    public String getId() {
        return id;
    } // ends: getId

    /** @return target mortgage application ID */
    public String getApplicationId() {
        return applicationId;
    } // ends: getApplicationId

    /** @return requested discount in basis points */
    public int getRequestedDiscountBps() {
        return requestedDiscountBps;
    } // ends: getRequestedDiscountBps

    /** @return business reason for the exception */
    public String getReason() {
        return reason;
    } // ends: getReason

    /** @return current lifecycle status */
    public RequestStatus getStatus() {
        return status;
    } // ends: getStatus

    /** @return business revision version starting at 1 */
    public int getVersion() {
        return version;
    } // ends: getVersion

    /** @return internal JPA optimistic lock version */
    public Long getLockVersion() {
        return lockVersion;
    } // ends: getLockVersion

    /** @return user ID of the creator */
    public String getCreatedBy() {
        return createdBy;
    } // ends: getCreatedBy

    /** @return creation timestamp */
    public Instant getCreatedAt() {
        return createdAt;
    } // ends: getCreatedAt

    /** @return last modification timestamp */
    public Instant getUpdatedAt() {
        return updatedAt;
    } // ends: getUpdatedAt

    /** @return user ID of the reviewer who decided, or {@code null} if pending */
    public String getDecidedBy() {
        return decidedBy;
    } // ends: getDecidedBy

    /** @return decision timestamp, or {@code null} if pending */
    public Instant getDecidedAt() {
        return decidedAt;
    } // ends: getDecidedAt

    /** @return reviewer comment, or {@code null} if pending */
    public String getDecisionComment() {
        return decisionComment;
    } // ends: getDecisionComment
} // ends: class
