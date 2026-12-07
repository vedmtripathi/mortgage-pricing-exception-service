package com.mortgage.pricing.service;

import com.mortgage.pricing.api.dto.PricingAdvisoryResponse;
import com.mortgage.pricing.config.PricingProperties;
import com.mortgage.pricing.domain.MortgageApplication;
import com.mortgage.pricing.domain.PricingExceptionRequest;
import com.mortgage.pricing.domain.RequestStatus;
import com.mortgage.pricing.exception.ResourceNotFoundException;
import com.mortgage.pricing.repository.MortgageApplicationRepository;
import com.mortgage.pricing.repository.PricingExceptionRequestRepository;
import java.util.Comparator;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Strictly read-only, policy-grounded advisory service for human reviewers and copilot tools.
 * Reads audited source-of-record entities and GitOps-bound {@link PricingProperties}, never mutating state.
 */
@Service
public class PricingAdvisoryService {

    private final PricingExceptionRequestRepository requestRepository;
    private final MortgageApplicationRepository applicationRepository;
    private final PricingProperties pricingProperties;

    /**
     * Constructs the read-only advisory service.
     *
     * @param requestRepository pricing exception request repository
     * @param applicationRepository mortgage application repository
     * @param pricingProperties GitOps-bound pricing policy thresholds
     */
    public PricingAdvisoryService(
            PricingExceptionRequestRepository requestRepository,
            MortgageApplicationRepository applicationRepository,
            PricingProperties pricingProperties) {
        this.requestRepository = requestRepository;
        this.applicationRepository = applicationRepository;
        this.pricingProperties = pricingProperties;
    } // ends: constructor

    /**
     * Computes deterministic policy-band metrics and closest historical precedent for a pricing exception request.
     *
     * @param requestId pricing exception request UUID
     * @return read-only {@link PricingAdvisoryResponse} requiring human reviewer confirmation
     */
    @Transactional(readOnly = true)
    public PricingAdvisoryResponse assess(String requestId) {
        PricingExceptionRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Pricing exception request not found: " + requestId));

        MortgageApplication application = applicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Mortgage application not found: " + request.getApplicationId()));

        int discountBps = request.getRequestedDiscountBps();
        int baseRateBps = application.getBaseRateBps();
        // Calculate net effective interest rate after applying requested discount
        int effectiveRateBps = baseRateBps - discountBps;

        // Classify discount using GitOps-configured policy thresholds
        String policyBand;
        String recommendation;
        if (effectiveRateBps <= 0 || discountBps > pricingProperties.elevatedBandMaxBps()) {
            policyBand = "HIGH_MARGIN_IMPACT_BAND";
            recommendation = "LIKELY_DECLINE_UNLESS_ESCALATED";
        } else if (discountBps <= pricingProperties.standardBandMaxBps()) {
            policyBand = "STANDARD_RETENTION_BAND";
            recommendation = "FAVORABLE_FOR_APPROVAL";
        } else {
            policyBand = "ELEVATED_EXCEPTION_BAND";
            recommendation = "REQUIRES_COLLATERAL_AND_LTV_CHECK";
        } // ends: if-else

        // Find closest historical APPROVED/DECLINED precedent by discount proximity
        Optional<PricingExceptionRequest> precedent = findClosestDecidedPrecedent(request.getId(), discountBps);
        String precedentSummary = precedent
                .map(p -> String.format("Closest decided precedent: %s (%s at %d bps).",
                        p.getId(), p.getStatus(), p.getRequestedDiscountBps()))
                .orElse("No prior decided precedents available.");

        String rationale = String.format(
                "Requested %d bps off base rate %d bps yields effective rate %d bps (%s). %s",
                discountBps, baseRateBps, effectiveRateBps, policyBand, precedentSummary);

        return new PricingAdvisoryResponse(
                request.getId(),
                application.getApplicationId(),
                discountBps,
                baseRateBps,
                effectiveRateBps,
                policyBand,
                recommendation,
                rationale,
                precedent.map(PricingExceptionRequest::getId).orElse(null),
                true,
                true);
    } // ends: assess

    /**
     * Finds the decided ({@code APPROVED} or {@code DECLINED}) request closest in discount bps.
     *
     * @param currentRequestId request ID to exclude from precedent lookup
     * @param discountBps target discount in basis points
     * @return closest decided precedent, if any exists
     */
    private Optional<PricingExceptionRequest> findClosestDecidedPrecedent(String currentRequestId, int discountBps) {
        return requestRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(r -> !r.getId().equals(currentRequestId))
                .filter(r -> r.getStatus() == RequestStatus.APPROVED || r.getStatus() == RequestStatus.DECLINED)
                .min(Comparator
                        .comparingInt((PricingExceptionRequest r) -> Math.abs(r.getRequestedDiscountBps() - discountBps))
                        .thenComparing(PricingExceptionRequest::getId));
    } // ends: findClosestDecidedPrecedent
} // ends: class
