package com.mortgage.pricing.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for querying the read-only pricing copilot.
 *
 * @param query natural-language or voice-transcribed question
 * @param applicationId optional context application ID selected in the UI
 */
public record AssistantQueryRequest(
        @NotBlank(message = "query must not be blank")
        @Size(max = 500, message = "query must not exceed 500 characters")
        String query,

        String applicationId
) {
} // ends: record
