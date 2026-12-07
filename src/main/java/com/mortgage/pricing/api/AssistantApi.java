package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.AssistantQueryRequest;
import com.mortgage.pricing.api.dto.AssistantQueryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * REST API contract and OpenAPI specification for the read-only pricing copilot and {@code .ics} review scheduler.
 */
@RequestMapping("/api/v1/assistant")
@Tag(name = "Pricing Copilot", description = "Read-only conversational assistant and .ics review scheduler")
public interface AssistantApi {

    /** HTTP header identifying the calling internal user. */
    String USER_HEADER = "X-User-Id";

    /**
     * Answers a natural-language or voice-transcribed pricing exception question using persisted data only.
     *
     * @param userId authenticated caller ID
     * @param payload validated query payload
     * @return {@code 200 OK} with read-only copilot response and optional calendar download link
     */
    @PostMapping("/query")
    @Operation(summary = "Ask the read-only pricing copilot a question (supports talk-back voice UI)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Copilot response generated"),
            @ApiResponse(responseCode = "400", description = "Blank or invalid query",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<AssistantQueryResponse> query(
            @Parameter(description = "Authenticated user ID", required = true, example = "reviewer.erik")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Valid @RequestBody AssistantQueryRequest payload);

    /**
     * Generates a downloadable RFC 5545 {@code .ics} calendar invite for reviewing a mortgage application.
     *
     * @param userId authenticated caller ID
     * @param applicationId target mortgage application ID
     * @return {@code 200 OK} with {@code text/calendar} attachment bytes
     */
    @GetMapping(value = "/calendar.ics", produces = "text/calendar")
    @Operation(summary = "Download an .ics calendar reminder for reviewing a mortgage application")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Calendar invite generated"),
            @ApiResponse(responseCode = "401", description = "Missing or unknown X-User-Id",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Mortgage application not found",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    ResponseEntity<byte[]> downloadReviewCalendar(
            @Parameter(description = "Authenticated user ID", required = true, example = "reviewer.erik")
            @RequestHeader(value = USER_HEADER, required = false) String userId,
            @Parameter(description = "Mortgage application ID", required = true, example = "APP-1001")
            @RequestParam String applicationId);
} // ends: interface
