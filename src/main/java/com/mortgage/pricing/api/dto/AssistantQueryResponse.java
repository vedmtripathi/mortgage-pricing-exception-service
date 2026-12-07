package com.mortgage.pricing.api.dto;

/**
 * Response payload returned by the read-only pricing copilot.
 *
 * @param intent classified query intent (e.g. {@code PENDING_LIST}, {@code ADVISORY}, {@code SCHEDULE_REVIEW})
 * @param answer grounded natural-language response suitable for text display and browser speech synthesis
 * @param referencedApplicationId application ID referenced by the answer, if any
 * @param referencedRequestId request ID referenced by the answer, if any
 * @param calendarUrl downloadable {@code .ics} endpoint URL when a review reminder was requested
 * @param advisoryOnly always {@code true} (read-only copilot cannot mutate workflow state)
 */
public record AssistantQueryResponse(
        String intent,
        String answer,
        String referencedApplicationId,
        String referencedRequestId,
        String calendarUrl,
        boolean advisoryOnly
) {
} // ends: record
