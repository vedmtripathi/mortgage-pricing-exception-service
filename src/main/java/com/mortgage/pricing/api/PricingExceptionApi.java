package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.CreatePricingExceptionRequest;
import com.mortgage.pricing.api.dto.DecisionRequest;
import com.mortgage.pricing.api.dto.HistoryEntryResponse;
import com.mortgage.pricing.api.dto.PricingAdvisoryResponse;
import com.mortgage.pricing.api.dto.PricingExceptionResponse;
import com.mortgage.pricing.api.dto.RevisePricingExceptionRequest;
import com.mortgage.pricing.domain.RequestStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * REST API contract and OpenAPI specification for managing mortgage pricing exception requests.
 */
@RequestMapping("/api/v1/pricing-exceptions")
@Tag(
        name = "Pricing Exceptions",
        description = "Create, revise, review, audit, and assess mortgage interest-rate pricing exception requests"
)
public interface PricingExceptionApi {

    /** HTTP header identifying the calling internal user. */
    String USER_HEADER = "X-User-Id";

    /** HTTP header carrying the client-generated idempotency token for safe retries. */
    String IDEMPOTENCY_HEADER = "Idempotency-Key";

    /**
     * Creates a new {@code PENDING} pricing exception request for an existing mortgage application.
     *
     * @param userId authenticated caller ID (must hold {@code RM} role)
     * @param idempotencyKey client-generated unique key preventing duplicate creation on retry
     * @param payload validated creation request payload
     * @return {@code 201 Created} with {@code Location}, {@code ETag}, and the created or replayed resource
     */
    @PostMapping
    @Operation(
            summary = "Create a pricing exception request (RM only, idempotent)",
            description = "Creates a new PENDING request at version 1 or replays the original 201 response when the same Idempotency-Key and payload are retried."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Request created or idempotent replay returned"),
            @ApiResponse(responseCode = "400", description = "Missing Idempotency-Key or invalid payload",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Caller does not hold RM role",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Mortgage application not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Idempotency-Key reused with a different payload",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<PricingExceptionResponse> create(
            @Parameter(description = "Authenticated user ID", required = true, example = "rm.anna")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Client-generated idempotency key", required = true, example = "req-app1001-001")
            @RequestHeader(value = IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody CreatePricingExceptionRequest payload);

    /**
     * Lists pricing exception requests, optionally filtered by application ID and/or status.
     *
     * @param userId authenticated caller ID
     * @param applicationId optional mortgage application identifier filter
     * @param status optional lifecycle status filter
     * @return {@code 200 OK} containing matching requests ordered newest first
     */
    @GetMapping
    @Operation(summary = "List pricing exception requests with optional filters")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Requests retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<List<PricingExceptionResponse>> list(
            @Parameter(description = "Authenticated user ID", required = true, example = "viewer.sara")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Optional application ID filter", example = "APP-1001")
            @RequestParam(required = false) String applicationId,
            @Parameter(description = "Optional request status filter")
            @RequestParam(required = false) RequestStatus status);

    /**
     * Fetches a single pricing exception request by its unique identifier.
     *
     * @param userId authenticated caller ID
     * @param id pricing exception request UUID
     * @return {@code 200 OK} with current {@code ETag} and request details
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get a pricing exception request by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Request found"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Pricing exception request not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<PricingExceptionResponse> getById(
            @Parameter(description = "Authenticated user ID", required = true, example = "reviewer.erik")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Pricing exception request ID", required = true)
            @PathVariable String id);

    /**
     * Revises the discount (and optionally reason) of a {@code PENDING} request, incrementing {@code version}.
     *
     * @param userId authenticated caller ID (must hold {@code RM} role)
     * @param ifMatch optional HTTP {@code If-Match} header carrying expected version
     * @param id pricing exception request UUID
     * @param payload validated revision payload
     * @return {@code 200 OK} with incremented {@code ETag} and updated request details
     */
    @PutMapping("/{id}")
    @Operation(
            summary = "Revise a PENDING pricing exception request (RM only)",
            description = "Updates requestedDiscountBps and optional reason while PENDING, incrementing version and appending a REVISED history entry."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Request revised"),
            @ApiResponse(responseCode = "400", description = "Invalid discount or mismatched If-Match/expectedVersion",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Caller does not hold RM role",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Pricing exception request not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Request is immutable or version does not match",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<PricingExceptionResponse> revise(
            @Parameter(description = "Authenticated user ID", required = true, example = "rm.anna")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Optional expected request version (e.g. \"1\" or 1)")
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Parameter(description = "Pricing exception request ID", required = true)
            @PathVariable String id,
            @Valid @RequestBody RevisePricingExceptionRequest payload);

    /**
     * Approves or declines a {@code PENDING} request after verifying {@code expectedVersion}.
     *
     * @param userId authenticated caller ID (must hold {@code REVIEWER} role)
     * @param ifMatch optional {@code If-Match} header alternative to {@code body.expectedVersion}
     * @param id pricing exception request UUID
     * @param payload validated decision payload
     * @return {@code 200 OK} with finalized decision metadata
     */
    @PostMapping("/{id}/decision")
    @Operation(
            summary = "Approve or decline a PENDING pricing exception request (REVIEWER only)",
            description = "Enforces optimistic version checking (expectedVersion or If-Match) so stale approvals fail with 409 Conflict."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Decision recorded"),
            @ApiResponse(responseCode = "400", description = "Missing expectedVersion or invalid payload",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Caller does not hold REVIEWER role",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Pricing exception request not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Stale version, immutable request, or duplicate approval",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<PricingExceptionResponse> decide(
            @Parameter(description = "Authenticated user ID", required = true, example = "reviewer.erik")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Optional expected request version alternative to body.expectedVersion")
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Parameter(description = "Pricing exception request ID", required = true)
            @PathVariable String id,
            @Valid @RequestBody DecisionRequest payload);

    /**
     * Retrieves the chronological, append-only audit history for a pricing exception request.
     *
     * @param userId authenticated caller ID
     * @param id pricing exception request UUID
     * @return {@code 200 OK} with ordered history entries
     */
    @GetMapping("/{id}/history")
    @Operation(summary = "Get the append-only audit history of a pricing exception request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Audit history retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Pricing exception request not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<List<HistoryEntryResponse>> getHistory(
            @Parameter(description = "Authenticated user ID", required = true, example = "viewer.sara")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Pricing exception request ID", required = true)
            @PathVariable String id);

    /**
     * Computes read-only, policy-grounded advisory metrics for a pricing exception request.
     *
     * @param userId authenticated caller ID
     * @param id pricing exception request UUID
     * @return {@code 200 OK} with advisory-only risk band and precedent context
     */
    @GetMapping("/{id}/advisory")
    @Operation(summary = "Get read-only, policy-grounded advisory metrics for a pricing exception request (HITL)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Advisory assessment computed"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Pricing exception request or application not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<PricingAdvisoryResponse> getAdvisory(
            @Parameter(description = "Authenticated user ID", required = true, example = "reviewer.erik")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Pricing exception request ID", required = true)
            @PathVariable String id);
} // ends: interface
