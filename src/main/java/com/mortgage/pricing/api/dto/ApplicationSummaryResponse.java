package com.mortgage.pricing.api.dto;

import com.mortgage.pricing.domain.MortgageApplication;

/**
 * Summary representation of a seeded mortgage application.
 *
 * @param applicationId unique application ID
 * @param applicantName applicant full name
 * @param loanAmount loan principal amount
 * @param baseRateBps standard base interest rate in basis points
 */
public record ApplicationSummaryResponse(
        String applicationId,
        String applicantName,
        long loanAmount,
        int baseRateBps
) {

    /**
     * Maps a {@link MortgageApplication} entity to a summary DTO.
     *
     * @param app persisted mortgage application
     * @return mapped summary record
     */
    public static ApplicationSummaryResponse from(MortgageApplication app) {
        return new ApplicationSummaryResponse(
                app.getApplicationId(),
                app.getApplicantName(),
                app.getLoanAmount(),
                app.getBaseRateBps()
        );
    } // ends: from
} // ends: record
