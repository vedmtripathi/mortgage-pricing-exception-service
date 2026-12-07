package com.mortgage.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Append-only audit log JPA entity capturing every lifecycle event on a {@link PricingExceptionRequest}.
 */
@Entity
@Table(name = "pricing_exception_history")
public class PricingExceptionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, length = 36)
    private String requestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private HistoryEventType eventType;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, length = 32)
    private UserRole actorRole;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "discount_bps", nullable = false)
    private int discountBps;

    @Column(name = "notes", nullable = false, length = 1000)
    private String notes;

    /** Default constructor required by JPA. */
    protected PricingExceptionHistory() {
    } // ends: constructor

    /**
     * Creates an immutable history record for a state transition.
     *
     * @param requestId parent request ID
     * @param eventType transition event type
     * @param actorId user ID performing the action
     * @param actorRole role of the actor at the time of action
     * @param occurredAt event timestamp
     * @param version request version after the event
     * @param discountBps discount in basis points at the time of event
     * @param notes reason or decision comment
     */
    public PricingExceptionHistory(
            String requestId,
            HistoryEventType eventType,
            String actorId,
            UserRole actorRole,
            Instant occurredAt,
            int version,
            int discountBps,
            String notes) {
        this.requestId = requestId;
        this.eventType = eventType;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.occurredAt = occurredAt;
        this.version = version;
        this.discountBps = discountBps;
        this.notes = notes;
    } // ends: constructor

    /** @return surrogate primary key */
    public Long getId() {
        return id;
    } // ends: getId

    /** @return parent pricing exception request ID */
    public String getRequestId() {
        return requestId;
    } // ends: getRequestId

    /** @return lifecycle event type */
    public HistoryEventType getEventType() {
        return eventType;
    } // ends: getEventType

    /** @return actor user ID */
    public String getActorId() {
        return actorId;
    } // ends: getActorId

    /** @return actor role at event time */
    public UserRole getActorRole() {
        return actorRole;
    } // ends: getActorRole

    /** @return event timestamp */
    public Instant getOccurredAt() {
        return occurredAt;
    } // ends: getOccurredAt

    /** @return business version associated with this event */
    public int getVersion() {
        return version;
    } // ends: getVersion

    /** @return discount in basis points at event time */
    public int getDiscountBps() {
        return discountBps;
    } // ends: getDiscountBps

    /** @return event notes or comment */
    public String getNotes() {
        return notes;
    } // ends: getNotes
} // ends: class
