package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.UserSummaryResponse;
import com.mortgage.pricing.service.ReferenceDataService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller implementing {@link UserApi} to expose seeded internal user personas.
 */
@RestController
public class UserController implements UserApi {

    private final ReferenceDataService referenceDataService;

    /**
     * Constructs the controller with the reference data service.
     *
     * @param referenceDataService service providing seeded user records
     */
    public UserController(ReferenceDataService referenceDataService) {
        this.referenceDataService = referenceDataService;
    } // ends: constructor

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<List<UserSummaryResponse>> listUsers() {
        return ResponseEntity.ok(referenceDataService.listUsers());
    } // ends: listUsers
} // ends: class
