package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.ApplicationSummaryResponse;
import com.mortgage.pricing.api.dto.ApprovedDiscountResponse;
import com.mortgage.pricing.service.PricingExceptionService;
import com.mortgage.pricing.service.ReferenceDataService;
import com.mortgage.pricing.service.UserAuthService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller implementing {@link ApplicationApi} for mortgage application and approved-discount lookups.
 */
@RestController
public class ApplicationController implements ApplicationApi {

    private final PricingExceptionService pricingExceptionService;
    private final ReferenceDataService referenceDataService;
    private final UserAuthService userAuthService;

    /**
     * Constructs the controller with required application, pricing, and authentication services.
     *
     * @param pricingExceptionService service handling approved-discount lookups
     * @param referenceDataService service providing seeded application summaries
     * @param userAuthService header-based user authentication service
     */
    public ApplicationController(
            PricingExceptionService pricingExceptionService,
            ReferenceDataService referenceDataService,
            UserAuthService userAuthService) {
        this.pricingExceptionService = pricingExceptionService;
        this.referenceDataService = referenceDataService;
        this.userAuthService = userAuthService;
    } // ends: constructor

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<List<ApplicationSummaryResponse>> listApplications(String userId) {
        // Authenticate internal user before exposing application reference data
        userAuthService.authenticate(userId);
        return ResponseEntity.ok(referenceDataService.listApplications());
    } // ends: listApplications

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<ApprovedDiscountResponse> getApprovedDiscount(String userId, String applicationId) {
        // Authenticate downstream caller and return active approved discount if present
        userAuthService.authenticate(userId);
        return ResponseEntity.ok(pricingExceptionService.getApprovedDiscount(applicationId));
    } // ends: getApprovedDiscount
} // ends: class
