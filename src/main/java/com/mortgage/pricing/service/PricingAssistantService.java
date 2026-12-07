package com.mortgage.pricing.service;

import com.mortgage.pricing.api.dto.AssistantQueryResponse;
import com.mortgage.pricing.api.dto.PricingAdvisoryResponse;
import com.mortgage.pricing.domain.MortgageApplication;
import com.mortgage.pricing.domain.PricingExceptionRequest;
import com.mortgage.pricing.domain.RequestStatus;
import com.mortgage.pricing.exception.ResourceNotFoundException;
import com.mortgage.pricing.repository.MortgageApplicationRepository;
import com.mortgage.pricing.repository.PricingExceptionRequestRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Strictly read-only conversational assistant and {@code .ics} review reminder generator.
 * Grounded solely in persisted H2/PostgreSQL entities; never mutates pricing exception state.
 */
@Service
public class PricingAssistantService {

    private static final Pattern APP_ID_PATTERN = Pattern.compile("\\b(APP-\\d+)\\b", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter ICS_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private final PricingExceptionRequestRepository requestRepository;
    private final MortgageApplicationRepository applicationRepository;
    private final PricingAdvisoryService advisoryService;

    /**
     * Constructs the read-only assistant service.
     *
     * @param requestRepository pricing exception request repository
     * @param applicationRepository mortgage application repository
     * @param advisoryService read-only policy advisory service
     */
    public PricingAssistantService(
            PricingExceptionRequestRepository requestRepository,
            MortgageApplicationRepository applicationRepository,
            PricingAdvisoryService advisoryService) {
        this.requestRepository = requestRepository;
        this.applicationRepository = applicationRepository;
        this.advisoryService = advisoryService;
    } // ends: constructor

    /**
     * Routes a natural-language or voice-transcribed query to a grounded read-only handler.
     *
     * @param rawQuery user prompt text
     * @param contextAppId fallback application ID selected in the UI
     * @return grounded {@link AssistantQueryResponse}
     */
    @Transactional(readOnly = true)
    public AssistantQueryResponse answer(String rawQuery, String contextAppId) {
        String q = rawQuery.toLowerCase(Locale.ROOT).trim();
        // Extract explicit APP-XXXX reference from prompt, falling back to UI-selected application
        String targetAppId = extractApplicationId(rawQuery)
                .orElseGet(() -> (contextAppId != null && !contextAppId.isBlank()) ? contextAppId.trim() : null);

        // Route intent deterministically without external LLM dependencies
        if (containsAny(q, "schedule", "calendar", "meeting", "reminder", "follow up", "follow-up", "book")) {
            return handleScheduleIntent(targetAppId);
        } // ends: if
        if (containsAny(q, "advisory", "risk", "band", "safe", "recommend", "rate", "effective")) {
            return handleAdvisoryIntent(targetAppId);
        } // ends: if
        if (containsAny(q, "pending", "queue", "waiting", "open")) {
            return handlePendingIntent(targetAppId);
        } // ends: if
        if (containsAny(q, "declined", "reject", "why")) {
            return handleDeclinedOrReasonIntent(targetAppId);
        } // ends: if
        if (containsAny(q, "approved", "discount")) {
            return handleApprovedIntent(targetAppId);
        } // ends: if

        // Default fallback: summarize live counts across all statuses
        List<PricingExceptionRequest> all = requestRepository.findAllByOrderByCreatedAtDesc();
        long pending = all.stream().filter(r -> r.getStatus() == RequestStatus.PENDING).count();
        long approved = all.stream().filter(r -> r.getStatus() == RequestStatus.APPROVED).count();
        long declined = all.stream().filter(r -> r.getStatus() == RequestStatus.DECLINED).count();

        String answer = String.format(
                "There are currently %d pending, %d approved, and %d declined pricing exception requests. "
                        + "You can ask about pending items, advisory for an application like APP-1001, "
                        + "why a request was declined, or ask me to schedule a review calendar invite.",
                pending, approved, declined);
        return new AssistantQueryResponse("SUMMARY", answer, targetAppId, null, null, true);
    } // ends: answer

    /**
     * Generates an RFC 5545 {@code .ics} calendar event for a 30-minute review follow-up.
     *
     * @param applicationId mortgage application identifier
     * @return formatted iCalendar string
     */
    @Transactional(readOnly = true)
    public String buildReviewCalendarIcs(String applicationId) {
        MortgageApplication app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Mortgage application not found: " + applicationId));

        // Enrich calendar event description with the latest request status if one exists
        Optional<PricingExceptionRequest> latest = requestRepository
                .findByApplicationIdOrderByCreatedAtDesc(applicationId)
                .stream()
                .findFirst();

        String details = latest
                .map(r -> String.format("Latest request %s is %s (%d bps, v%d). Reason: %s",
                        r.getId(), r.getStatus(), r.getRequestedDiscountBps(), r.getVersion(), r.getReason()))
                .orElse("No pricing exception requests found yet for this application.");

        // Schedule reminder for tomorrow 10:00-10:30 UTC
        LocalDateTime startUtc = LocalDateTime.now(ZoneOffset.UTC).plusDays(1).withHour(10).withMinute(0).withSecond(0);
        LocalDateTime endUtc = startUtc.plusMinutes(30);
        String nowStamp = LocalDateTime.now(ZoneOffset.UTC).format(ICS_TIME_FORMAT);

        return "BEGIN:VCALENDAR\r\n"
                + "VERSION:2.0\r\n"
                + "PRODID:-//Mortgage Pricing Exception Service//Review Scheduler//EN\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:" + UUID.randomUUID() + "@mortgage-pricing.local\r\n"
                + "DTSTAMP:" + nowStamp + "\r\n"
                + "DTSTART:" + startUtc.format(ICS_TIME_FORMAT) + "\r\n"
                + "DTEND:" + endUtc.format(ICS_TIME_FORMAT) + "\r\n"
                + "SUMMARY:Pricing Exception Review - " + app.getApplicationId() + " (" + app.getApplicantName() + ")\r\n"
                + "DESCRIPTION:" + escapeIcsText(details + " | Base rate: " + app.getBaseRateBps() + " bps.") + "\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";
    } // ends: buildReviewCalendarIcs

    /**
     * Builds a calendar scheduling response pointing to the {@code .ics} download endpoint.
     *
     * @param targetAppId optional application ID
     * @return scheduling {@link AssistantQueryResponse}
     */
    private AssistantQueryResponse handleScheduleIntent(String targetAppId) {
        String appId = targetAppId != null ? targetAppId : "APP-1001";
        MortgageApplication app = applicationRepository.findById(appId)
                .orElseThrow(() -> new ResourceNotFoundException("Mortgage application not found: " + appId));
        String calendarUrl = "/api/v1/assistant/calendar.ics?applicationId=" + app.getApplicationId();
        String answer = String.format(
                "Prepared a 30-minute review follow-up calendar invite for %s (%s, base rate %d bps). "
                        + "Click Download Calendar (.ics) to add it to Outlook, Google, or Apple Calendar.",
                app.getApplicationId(), app.getApplicantName(), app.getBaseRateBps());
        return new AssistantQueryResponse("SCHEDULE_REVIEW", answer, app.getApplicationId(), null, calendarUrl, true);
    } // ends: handleScheduleIntent

    /**
     * Delegates to {@link PricingAdvisoryService} to summarize grounded risk and policy band metrics.
     *
     * @param targetAppId optional application ID
     * @return advisory {@link AssistantQueryResponse}
     */
    private AssistantQueryResponse handleAdvisoryIntent(String targetAppId) {
        Optional<PricingExceptionRequest> target = findTargetRequest(targetAppId, RequestStatus.PENDING)
                .or(() -> findTargetRequest(targetAppId, null));
        if (target.isEmpty()) {
            return new AssistantQueryResponse(
                    "ADVISORY",
                    "No pricing exception request found to assess.",
                    targetAppId,
                    null,
                    null,
                    true);
        } // ends: if

        PricingAdvisoryResponse adv = advisoryService.assess(target.get().getId());
        String answer = String.format(
                "Advisory for %s (request %s): %d bps off %d bps gives an effective rate of %d bps. "
                        + "Policy band is %s with recommendation %s. Human reviewer approval is still required.",
                adv.applicationId(), adv.requestId(), adv.requestedDiscountBps(), adv.baseRateBps(),
                adv.effectiveRateBps(), adv.policyBand(), adv.recommendation());
        return new AssistantQueryResponse("ADVISORY", answer, adv.applicationId(), adv.requestId(), null, true);
    } // ends: handleAdvisoryIntent

    /**
     * Summarizes currently {@code PENDING} requests for the target application or globally.
     *
     * @param targetAppId optional application ID filter
     * @return pending summary {@link AssistantQueryResponse}
     */
    private AssistantQueryResponse handlePendingIntent(String targetAppId) {
        List<PricingExceptionRequest> pending = targetAppId != null
                ? requestRepository.findByApplicationIdAndStatusOrderByCreatedAtDesc(targetAppId, RequestStatus.PENDING)
                : requestRepository.findByStatusOrderByCreatedAtDesc(RequestStatus.PENDING);

        if (pending.isEmpty()) {
            return new AssistantQueryResponse("PENDING_LIST", "There are no pending pricing exception requests.", targetAppId, null, null, true);
        } // ends: if

        String summary = pending.stream()
                .limit(5)
                .map(r -> String.format("%s (%d bps, version %d)", r.getApplicationId(), r.getRequestedDiscountBps(), r.getVersion()))
                .collect(Collectors.joining("; "));
        String answer = String.format("Found %d pending request(s): %s.", pending.size(), summary);
        return new AssistantQueryResponse(
                "PENDING_LIST", answer, pending.get(0).getApplicationId(), pending.get(0).getId(), null, true);
    } // ends: handlePendingIntent

    /**
     * Explains why a matching pricing exception request was declined.
     *
     * @param targetAppId optional application ID filter
     * @return decline explanation {@link AssistantQueryResponse}
     */
    private AssistantQueryResponse handleDeclinedOrReasonIntent(String targetAppId) {
        Optional<PricingExceptionRequest> declined = findTargetRequest(targetAppId, RequestStatus.DECLINED);
        if (declined.isPresent()) {
            PricingExceptionRequest r = declined.get();
            String answer = String.format(
                    "Request %s for %s (%d bps) was declined by %s. Reason: %s.",
                    r.getId(), r.getApplicationId(), r.getRequestedDiscountBps(),
                    r.getDecidedBy(), r.getDecisionComment());
            return new AssistantQueryResponse("DECLINED_INFO", answer, r.getApplicationId(), r.getId(), null, true);
        } // ends: if
        return new AssistantQueryResponse(
                "DECLINED_INFO", "No declined pricing exception request found for that query.", targetAppId, null, null, true);
    } // ends: handleDeclinedOrReasonIntent

    /**
     * Reports the active approved discount matching the query.
     *
     * @param targetAppId optional application ID filter
     * @return approved discount {@link AssistantQueryResponse}
     */
    private AssistantQueryResponse handleApprovedIntent(String targetAppId) {
        Optional<PricingExceptionRequest> approved = findTargetRequest(targetAppId, RequestStatus.APPROVED);
        if (approved.isPresent()) {
            PricingExceptionRequest r = approved.get();
            String answer = String.format(
                    "%s has an approved discount of %d bps (request %s, approved by %s).",
                    r.getApplicationId(), r.getRequestedDiscountBps(), r.getId(), r.getDecidedBy());
            return new AssistantQueryResponse("APPROVED_DISCOUNT", answer, r.getApplicationId(), r.getId(), null, true);
        } // ends: if
        return new AssistantQueryResponse(
                "APPROVED_DISCOUNT", "No approved pricing exception discount found.", targetAppId, null, null, true);
    } // ends: handleApprovedIntent

    /**
     * Resolves the most recent request matching optional {@code targetAppId} and {@code status}.
     *
     * @param targetAppId optional application ID
     * @param status optional status filter
     * @return matching request if found
     */
    private Optional<PricingExceptionRequest> findTargetRequest(String targetAppId, RequestStatus status) {
        if (targetAppId != null && status != null) {
            return requestRepository.findByApplicationIdAndStatusOrderByCreatedAtDesc(targetAppId, status)
                    .stream().findFirst();
        } // ends: if
        if (targetAppId != null) {
            return requestRepository.findByApplicationIdOrderByCreatedAtDesc(targetAppId).stream().findFirst();
        } // ends: if
        if (status != null) {
            return requestRepository.findByStatusOrderByCreatedAtDesc(status).stream().findFirst();
        } // ends: if
        return requestRepository.findAllByOrderByCreatedAtDesc().stream().findFirst();
    } // ends: findTargetRequest

    /**
     * Extracts an {@code APP-XXXX} token from free-text input.
     *
     * @param text user query
     * @return uppercase application ID if matched
     */
    private Optional<String> extractApplicationId(String text) {
        Matcher m = APP_ID_PATTERN.matcher(text);
        if (m.find()) {
            return Optional.of(m.group(1).toUpperCase(Locale.ROOT));
        } // ends: if
        return Optional.empty();
    } // ends: extractApplicationId

    /**
     * Checks whether {@code haystack} contains any of the supplied keyword {@code needles}.
     *
     * @param haystack lowercased input text
     * @param needles keywords to test
     * @return {@code true} if any keyword matches
     */
    private boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            } // ends: if
        } // ends: for
        return false;
    } // ends: containsAny

    /**
     * Escapes special characters per RFC 5545 for iCalendar {@code DESCRIPTION} text.
     *
     * @param value raw text
     * @return RFC 5545 escaped text
     */
    private String escapeIcsText(String value) {
        return value.replace("\\", "\\\\")
                .replace("\r", "")
                .replace("\n", "\\n")
                .replace(",", "\\,")
                .replace(";", "\\;");
    } // ends: escapeIcsText
} // ends: class
