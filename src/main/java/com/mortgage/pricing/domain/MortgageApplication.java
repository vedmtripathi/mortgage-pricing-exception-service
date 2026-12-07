package com.mortgage.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * JPA entity representing a mortgage application persisted in {@code mortgage_applications}.
 */
@Entity
@Table(name = "mortgage_applications")
public class MortgageApplication {

    @Id
    @Column(name = "application_id", nullable = false, length = 64)
    private String applicationId;

    @Column(name = "applicant_name", nullable = false, length = 120)
    private String applicantName;

    @Column(name = "loan_amount", nullable = false)
    private long loanAmount;

    @Column(name = "base_rate_bps", nullable = false)
    private int baseRateBps;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Default constructor required by JPA. */
    protected MortgageApplication() {
    } // ends: constructor

    /** @return unique mortgage application identifier */
    public String getApplicationId() {
        return applicationId;
    } // ends: getApplicationId

    /** @return applicant full name */
    public String getApplicantName() {
        return applicantName;
    } // ends: getApplicantName

    /** @return requested mortgage principal amount */
    public long getLoanAmount() {
        return loanAmount;
    } // ends: getLoanAmount

    /** @return standard interest rate in basis points before any approved discount */
    public int getBaseRateBps() {
        return baseRateBps;
    } // ends: getBaseRateBps

    /** @return timestamp when the application was created */
    public Instant getCreatedAt() {
        return createdAt;
    } // ends: getCreatedAt
} // ends: class
