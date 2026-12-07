package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.CreatePricingExceptionRequest;
import com.mortgage.pricing.api.dto.DecisionRequest;
import com.mortgage.pricing.api.dto.HistoryEntryResponse;
import com.mortgage.pricing.api.dto.PricingAdvisoryResponse;
import com.mortgage.pricing.api.dto.PricingExceptionResponse;
import com.mortgage.pricing.api.dto.RevisePricingExceptionRequest;
import com.mortgage.pricing.domain.AppUser;
import com.mortgage.pricing.domain.RequestStatus;
import com.mortgage.pricing.domain.UserRole;
import com.mortgage.pricing.exception.BadRequestException;
import com.mortgage.pricing.service.PricingAdvisoryService;
import com.mortgage.pricing.service.PricingExceptionService;
import com.mortgage.pricing.service.UserAuthService;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST controller implementing {@link PricingExceptionApi} endpoints for pricing exception workflows.
 * All Swagger/OpenAPI and web binding metadata lives on {@link PricingExceptionApi}.
 */
@RestController
public class PricingExceptionController implements PricingExceptionApi {

    private final PricingExceptionService pricingExceptionService;
    private final PricingAdvisoryService pricingAdvisoryService;
    private final UserAuthService userAuthService;

    /**
     * Constructs the controller with required domain and authentication services.
     *
     * @param pricingExceptionService core transactional pricing exception service
     * @param pricingAdvisoryService read-only policy advisory service
     * @param userAuthService header-based user authentication and role verifier
     */
    public PricingExceptionController(
            PricingExceptionService pricingExceptionService,
            PricingAdvisoryService pricingAdvisoryService,
            UserAuthService userAuthService) {
        this.pricingExceptionService = pricingExceptionService;
        this.pricingAdvisoryService = pricingAdvisoryService;
        this.userAuthService = userAuthService;
    } // ends: constructor

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<PricingExceptionResponse> create(
            String userId,
            String idempotencyKey,
            CreatePricingExceptionRequest payload) {
        // Enforce RM role before creating or replaying a pricing exception request
        AppUser actor = userAuthService.requireRole(userId, UserRole.RM);
        PricingExceptionResponse response = pricingExceptionService.create(actor, idempotencyKey, payload);

        // Build Location URI pointing to the created/replayed resource
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location)
                .eTag(formatEtag(response.version()))
                .body(response);
    } // ends: create

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<List<PricingExceptionResponse>> list(
            String userId,
            String applicationId,
            RequestStatus status) {
        // Any authenticated internal user may inspect requests
        userAuthService.authenticate(userId);
        return ResponseEntity.ok(pricingExceptionService.list(applicationId, status));
    } // ends: list

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<PricingExceptionResponse> getById(String userId, String id) {
        userAuthService.authenticate(userId);
        PricingExceptionResponse response = pricingExceptionService.getById(id);
        return ResponseEntity.ok()
                .eTag(formatEtag(response.version()))
                .body(response);
    } // ends: getById

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<PricingExceptionResponse> revise(
            String userId,
            String ifMatch,
            String id,
            RevisePricingExceptionRequest payload) {
        // Only RMs may revise PENDING requests; reconcile optional If-Match and body expectedVersion
        AppUser actor = userAuthService.requireRole(userId, UserRole.RM);
        Integer expectedVersion = resolveExpectedVersion(ifMatch, payload.expectedVersion());
        PricingExceptionResponse response = pricingExceptionService.revise(actor, id, payload, expectedVersion);
        return ResponseEntity.ok()
                .eTag(formatEtag(response.version()))
                .body(response);
    } // ends: revise

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<PricingExceptionResponse> decide(
            String userId,
            String ifMatch,
            String id,
            DecisionRequest payload) {
        // Only REVIEWERs may approve or decline, guarded by expectedVersion optimistic check
        AppUser actor = userAuthService.requireRole(userId, UserRole.REVIEWER);
        Integer expectedVersion = resolveExpectedVersion(ifMatch, payload.expectedVersion());
        PricingExceptionResponse response = pricingExceptionService.decide(actor, id, payload, expectedVersion);
        return ResponseEntity.ok()
                .eTag(formatEtag(response.version()))
                .body(response);
    } // ends: decide

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<List<HistoryEntryResponse>> getHistory(String userId, String id) {
        userAuthService.authenticate(userId);
        return ResponseEntity.ok(pricingExceptionService.getHistory(id));
    } // ends: getHistory

    /** {@inheritDoc} */
    @Override
    public ResponseEntity<PricingAdvisoryResponse> getAdvisory(String userId, String id) {
        userAuthService.authenticate(userId);
        return ResponseEntity.ok(pricingAdvisoryService.assess(id));
    } // ends: getAdvisory

    /**
     * Resolves the effective expected version from {@code If-Match} header and/or request body.
     *
     * @param ifMatchHeader raw {@code If-Match} header value (may be null)
     * @param bodyExpectedVersion version from JSON body (may be null)
     * @return resolved expected version, or {@code null} if neither was supplied
     */
    private Integer resolveExpectedVersion(String ifMatchHeader, Integer bodyExpectedVersion) {
        if (ifMatchHeader == null || ifMatchHeader.isBlank()) {
            return bodyExpectedVersion;
        } // ends: if

        int parsed = parseIfMatchVersion(ifMatchHeader);
        // Reject conflicting version hints when client passes both header and body values
        if (bodyExpectedVersion != null && !bodyExpectedVersion.equals(parsed)) {
            throw new BadRequestException(
                    "If-Match header (" + parsed + ") does not match expectedVersion (" + bodyExpectedVersion + ")");
        } // ends: if
        return parsed;
    } // ends: resolveExpectedVersion

    /**
     * Parses a strong or weak ETag string (e.g. {@code "1"}, {@code W/"1"}, {@code 1}) into a positive integer.
     *
     * @param headerValue raw {@code If-Match} header value
     * @return parsed positive integer version
     */
    private int parseIfMatchVersion(String headerValue) {
        String normalized = headerValue.trim();
        if (normalized.startsWith("W/")) {
            normalized = normalized.substring(2).trim();
        } // ends: if
        if (normalized.length() >= 2 && normalized.startsWith("\"") && normalized.endsWith("\"")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        } // ends: if

        try {
            int version = Integer.parseInt(normalized);
            if (version < 1) {
                throw new BadRequestException("If-Match version must be a positive integer");
            } // ends: if
            return version;
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid If-Match header; expected an integer version such as \"1\"");
        } // ends: try-catch
    } // ends: parseIfMatchVersion

    /**
     * Formats an integer version as an HTTP quoted ETag value.
     *
     * @param version request business version
     * @return quoted ETag string
     */
    private String formatEtag(int version) {
        return "\"" + version + "\"";
    } // ends: formatEtag
} // ends: class
