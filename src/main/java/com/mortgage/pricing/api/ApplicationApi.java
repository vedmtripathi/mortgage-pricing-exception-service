package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.ApplicationSummaryResponse;
import com.mortgage.pricing.api.dto.ApprovedDiscountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * REST API contract and OpenAPI specification for mortgage application lookups and approved discount queries.
 */
@RequestMapping("/api/v1/applications")
@Tag(
        name = "Mortgage Applications",
        description = "Lookup mortgage applications and active approved pricing discounts"
)
public interface ApplicationApi {

    /** HTTP header identifying the calling internal user. */
    String USER_HEADER = "X-User-Id";

    /**
     * Lists all seeded mortgage applications ordered by application ID.
     *
     * @param userId authenticated caller ID
     * @return {@code 200 OK} with application summaries
     */
    @GetMapping
    @Operation(summary = "List seeded mortgage applications")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Applications retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<List<ApplicationSummaryResponse>> listApplications(
            @Parameter(description = "Authenticated user ID", required = true, example = "rm.anna")
            @RequestHeader(value = USER_HEADER, required = false) String userId);

    /**
     * Retrieves the active {@code APPROVED} pricing discount for the given mortgage application.
     *
     * @param userId authenticated caller ID
     * @param applicationId mortgage application identifier
     * @return {@code 200 OK} with approved discount details, or {@code 404 Not Found} if none exists
     */
    @GetMapping("/{applicationId}/approved-discount")
    @Operation(summary = "Get the active approved pricing discount for a mortgage application")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Approved discount found"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Application not found or has no approved discount",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<ApprovedDiscountResponse> getApprovedDiscount(
            @Parameter(description = "Authenticated user ID", required = true, example = "viewer.sara")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Mortgage application ID", required = true, example = "APP-1002")
            @PathVariable String applicationId);
} // ends: interface
