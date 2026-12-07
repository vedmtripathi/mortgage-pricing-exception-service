package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.AssistantQueryRequest;
import com.mortgage.pricing.api.dto.AssistantQueryResponse;
import com.mortgage.pricing.exception.BadRequestException;
import com.mortgage.pricing.service.PricingAssistantService;
import com.mortgage.pricing.service.UserAuthService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller implementing {@link AssistantApi} for read-only copilot queries and {@code .ics} downloads.
 */
@RestController
public class AssistantController implements AssistantApi {

    private final PricingAssistantService assistantService;
    private final UserAuthService userAuthService;

    /**
     * Constructs the controller with the assistant and authentication services.
     *
     * @param assistantService read-only copilot and calendar generation service
     * @param userAuthService header-based user authentication service
     */
    public AssistantController(
            PricingAssistantService assistantService,
            UserAuthService userAuthService) {
        this.assistantService = assistantService;
        this.userAuthService = userAuthService;
    } // ends: constructor

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<AssistantQueryResponse> query(String userId, AssistantQueryRequest payload) {
        // Authenticate caller before answering grounded read-only queries
        userAuthService.authenticate(userId);
        return ResponseEntity.ok(assistantService.answer(payload.query(), payload.applicationId()));
    } // ends: query

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<byte[]> downloadReviewCalendar(String userId, String applicationId) {
        userAuthService.authenticate(userId);
        if (applicationId == null || applicationId.isBlank()) {
            throw new BadRequestException("applicationId query parameter must not be blank");
        } // ends: if
        String normalizedAppId = applicationId.trim();
        String ics = assistantService.buildReviewCalendarIcs(normalizedAppId);

        // Return downloadable RFC 5545 text/calendar payload
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "calendar", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("pricing-review-" + normalizedAppId + ".ics")
                .build());
        return ResponseEntity.ok().headers(headers).body(ics.getBytes(StandardCharsets.UTF_8));
    } // ends: downloadReviewCalendar
} // ends: class
