package com.mortgage.pricing.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mortgage.pricing.api.dto.ApprovedDiscountResponse;
import com.mortgage.pricing.api.dto.CreatePricingExceptionRequest;
import com.mortgage.pricing.api.dto.DecisionRequest;
import com.mortgage.pricing.api.dto.DecisionType;
import com.mortgage.pricing.api.dto.HistoryEntryResponse;
import com.mortgage.pricing.api.dto.PricingExceptionResponse;
import com.mortgage.pricing.api.dto.RevisePricingExceptionRequest;
import com.mortgage.pricing.config.PricingProperties;
import com.mortgage.pricing.domain.AppUser;
import com.mortgage.pricing.domain.HistoryEventType;
import com.mortgage.pricing.domain.IdempotencyRecord;
import com.mortgage.pricing.domain.PricingExceptionHistory;
import com.mortgage.pricing.domain.PricingExceptionRequest;
import com.mortgage.pricing.domain.RequestStatus;
import com.mortgage.pricing.exception.BadRequestException;
import com.mortgage.pricing.exception.ConflictException;
import com.mortgage.pricing.exception.ResourceNotFoundException;
import com.mortgage.pricing.repository.IdempotencyRecordRepository;
import com.mortgage.pricing.repository.MortgageApplicationRepository;
import com.mortgage.pricing.repository.PricingExceptionHistoryRepository;
import com.mortgage.pricing.repository.PricingExceptionRequestRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Core application service enforcing pricing exception business rules:
 * idempotent creation, {@code PENDING}-only revisions, optimistic version checking on decisions,
 * terminal immutability, and append-only audit history.
 */
@Service
public class PricingExceptionService {

    private final PricingExceptionRequestRepository requestRepository;
    private final PricingExceptionHistoryRepository historyRepository;
    private final MortgageApplicationRepository applicationRepository;
    private final IdempotencyRecordRepository idempotencyRepository;
    private final PricingProperties pricingProperties;
    private final ObjectMapper objectMapper;

    /**
     * Constructs the core pricing exception service with required repositories and properties.
     *
     * @param requestRepository pricing exception aggregate repository
     * @param historyRepository append-only history repository
     * @param applicationRepository mortgage application repository
     * @param idempotencyRepository idempotency record repository
     * @param pricingProperties configuration holding maximum allowed discount bps
     * @param objectMapper Jackson mapper for serializing/deserializing idempotent responses
     */
    public PricingExceptionService(
            PricingExceptionRequestRepository requestRepository,
            PricingExceptionHistoryRepository historyRepository,
            MortgageApplicationRepository applicationRepository,
            IdempotencyRecordRepository idempotencyRepository,
            PricingProperties pricingProperties,
            ObjectMapper objectMapper) {
        this.requestRepository = requestRepository;
        this.historyRepository = historyRepository;
        this.applicationRepository = applicationRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.pricingProperties = pricingProperties;
        this.objectMapper = objectMapper;
    } // ends: constructor

    /**
     * Creates a new {@code PENDING} pricing exception request idempotently.
     * Replays the stored response if {@code idempotencyKey} matches an identical payload,
     * or throws {@link ConflictException} if the payload differs.
     *
     * @param actor authenticated RM creating the request
     * @param idempotencyKey client-supplied idempotency token
     * @param payload validated creation payload
     * @return created or replayed {@link PricingExceptionResponse}
     */
    @Transactional
    public PricingExceptionResponse create(
            AppUser actor,
            String idempotencyKey,
            CreatePricingExceptionRequest payload) {
        // Require non-blank Idempotency-Key so retries can be safely deduplicated
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("Idempotency-Key header must not be blank");
        } // ends: if

        String normalizedKey = idempotencyKey.trim();
        String normalizedAppId = payload.applicationId().trim();
        String normalizedReason = payload.reason().trim();
        validateDiscountRange(payload.requestedDiscountBps());

        // Compute deterministic SHA-256 fingerprint over normalized creation fields
        String requestHash = hashCreatePayload(
                normalizedAppId, payload.requestedDiscountBps(), normalizedReason);

        var existingRecord = idempotencyRepository.findById(normalizedKey);
        if (existingRecord.isPresent()) {
            IdempotencyRecord record = existingRecord.get();
            // Reject key reuse if payload changed; otherwise replay stored response without side effects
            if (!record.getRequestHash().equals(requestHash)) {
                throw new ConflictException(
                        "Idempotency-Key '" + normalizedKey + "' was already used with a different payload");
            } // ends: if
            return deserializeResponse(record.getResponseBody());
        } // ends: if

        // Verify target mortgage application exists before creating the request
        if (!applicationRepository.existsById(normalizedAppId)) {
            throw new ResourceNotFoundException("Mortgage application not found: " + normalizedAppId);
        } // ends: if

        Instant now = Instant.now();
        String id = UUID.randomUUID().toString();
        PricingExceptionRequest entity = new PricingExceptionRequest(
                id,
                normalizedAppId,
                payload.requestedDiscountBps(),
                normalizedReason,
                actor.getUserId(),
                now);
        requestRepository.saveAndFlush(entity);

        // Append initial CREATED event to the immutable audit trail
        historyRepository.save(new PricingExceptionHistory(
                id,
                HistoryEventType.CREATED,
                actor.getUserId(),
                actor.getRole(),
                now,
                entity.getVersion(),
                entity.getRequestedDiscountBps(),
                normalizedReason));

        // Persist idempotency snapshot in the same transaction as request + history creation
        PricingExceptionResponse response = PricingExceptionResponse.from(entity);
        idempotencyRepository.save(new IdempotencyRecord(
                normalizedKey,
                requestHash,
                id,
                201,
                serializeResponse(response),
                now));
        return response;
    } // ends: create

    /**
     * Retrieves a single pricing exception request by ID.
     *
     * @param id request UUID
     * @return request representation
     */
    @Transactional(readOnly = true)
    public PricingExceptionResponse getById(String id) {
        PricingExceptionRequest entity = findRequestOrThrow(id);
        return PricingExceptionResponse.from(entity);
    } // ends: getById

    /**
     * Lists pricing exception requests filtered optionally by {@code applicationId} and/or {@code status}.
     *
     * @param applicationId optional application ID filter
     * @param status optional status filter
     * @return matching requests sorted by creation time descending
     */
    @Transactional(readOnly = true)
    public List<PricingExceptionResponse> list(String applicationId, RequestStatus status) {
        String appFilter = (applicationId != null && !applicationId.isBlank()) ? applicationId.trim() : null;
        List<PricingExceptionRequest> results;

        // Dispatch to the narrowest Spring Data query matching supplied filter parameters
        if (appFilter != null && status != null) {
            results = requestRepository.findByApplicationIdAndStatusOrderByCreatedAtDesc(appFilter, status);
        } else if (appFilter != null) {
            results = requestRepository.findByApplicationIdOrderByCreatedAtDesc(appFilter);
        } else if (status != null) {
            results = requestRepository.findByStatusOrderByCreatedAtDesc(status);
        } else {
            results = requestRepository.findAllByOrderByCreatedAtDesc();
        } // ends: if-else

        return results.stream().map(PricingExceptionResponse::from).toList();
    } // ends: list

    /**
     * Revises a {@code PENDING} request's discount (and optional reason), incrementing {@code version}.
     *
     * @param actor authenticated RM revising the request
     * @param id request UUID
     * @param payload validated revision payload
     * @param expectedVersion optional expected version for optimistic concurrency
     * @return updated request representation
     */
    @Transactional
    public PricingExceptionResponse revise(
            AppUser actor,
            String id,
            RevisePricingExceptionRequest payload,
            Integer expectedVersion) {
        validateDiscountRange(payload.requestedDiscountBps());

        // Validate optional reason is non-blank if explicitly supplied
        String newReason = null;
        if (payload.reason() != null) {
            if (payload.reason().isBlank()) {
                throw new BadRequestException("reason must not be blank when provided");
            } // ends: if
            newReason = payload.reason().trim();
        } // ends: if

        PricingExceptionRequest entity = findRequestOrThrow(id);
        // Prevent modifying already APPROVED or DECLINED requests
        ensurePending(entity);

        if (expectedVersion != null && entity.getVersion() != expectedVersion) {
            throw new ConflictException(
                    "Version mismatch: expected " + expectedVersion + " but current version is " + entity.getVersion());
        } // ends: if

        // Apply revision (increments version) and append REVISED audit entry
        Instant now = Instant.now();
        entity.revise(payload.requestedDiscountBps(), newReason, now);
        requestRepository.saveAndFlush(entity);

        String notes = newReason != null ? newReason : entity.getReason();
        historyRepository.save(new PricingExceptionHistory(
                entity.getId(),
                HistoryEventType.REVISED,
                actor.getUserId(),
                actor.getRole(),
                now,
                entity.getVersion(),
                entity.getRequestedDiscountBps(),
                notes));

        return PricingExceptionResponse.from(entity);
    } // ends: revise

    /**
     * Approves or declines a {@code PENDING} request after verifying {@code expectedVersion}.
     *
     * @param actor authenticated Reviewer making the decision
     * @param id request UUID
     * @param payload validated decision payload
     * @param expectedVersion mandatory expected version preventing stale approvals
     * @return finalized request representation
     */
    @Transactional
    public PricingExceptionResponse decide(
            AppUser actor,
            String id,
            DecisionRequest payload,
            Integer expectedVersion) {
        // Require explicit expectedVersion so reviewers always decide on the exact version they inspected
        if (expectedVersion == null) {
            throw new BadRequestException("expectedVersion (or If-Match header) is required for review decisions");
        } // ends: if

        PricingExceptionRequest entity = findRequestOrThrow(id);
        ensurePending(entity);

        // Reject stale decisions if an RM revised the discount after the reviewer loaded the request
        if (entity.getVersion() != expectedVersion) {
            throw new ConflictException(
                    "Stale review version: expected " + expectedVersion
                            + " but current version is " + entity.getVersion());
        } // ends: if

        RequestStatus targetStatus = payload.decision() == DecisionType.APPROVED
                ? RequestStatus.APPROVED
                : RequestStatus.DECLINED;

        // Enforce at most one active APPROVED exception per mortgage application
        if (targetStatus == RequestStatus.APPROVED
                && requestRepository.existsByApplicationIdAndStatus(entity.getApplicationId(), RequestStatus.APPROVED)) {
            throw new ConflictException(
                    "Application '" + entity.getApplicationId() + "' already has an APPROVED pricing exception");
        } // ends: if

        String comment = (payload.comment() != null && !payload.comment().isBlank())
                ? payload.comment().trim()
                : (targetStatus == RequestStatus.APPROVED ? "Approved by reviewer" : "Declined by reviewer");

        // Finalize request status and append terminal APPROVED/DECLINED audit entry
        Instant now = Instant.now();
        entity.decide(targetStatus, actor.getUserId(), comment, now);
        requestRepository.saveAndFlush(entity);

        HistoryEventType eventType = targetStatus == RequestStatus.APPROVED
                ? HistoryEventType.APPROVED
                : HistoryEventType.DECLINED;
        historyRepository.save(new PricingExceptionHistory(
                entity.getId(),
                eventType,
                actor.getUserId(),
                actor.getRole(),
                now,
                entity.getVersion(),
                entity.getRequestedDiscountBps(),
                comment));

        return PricingExceptionResponse.from(entity);
    } // ends: decide

    /**
     * Returns the chronological append-only history for a pricing exception request.
     *
     * @param id request UUID
     * @return ordered list of history entries
     */
    @Transactional(readOnly = true)
    public List<HistoryEntryResponse> getHistory(String id) {
        if (!requestRepository.existsById(id)) {
            throw new ResourceNotFoundException("Pricing exception request not found: " + id);
        } // ends: if
        return historyRepository.findByRequestIdOrderByOccurredAtAscIdAsc(id)
                .stream()
                .map(HistoryEntryResponse::from)
                .toList();
    } // ends: getHistory

    /**
     * Fetches the active approved discount for a mortgage application for downstream consumption.
     *
     * @param applicationId mortgage application ID
     * @return approved discount details
     */
    @Transactional(readOnly = true)
    public ApprovedDiscountResponse getApprovedDiscount(String applicationId) {
        String normalizedAppId = applicationId != null ? applicationId.trim() : "";
        if (!applicationRepository.existsById(normalizedAppId)) {
            throw new ResourceNotFoundException("Mortgage application not found: " + normalizedAppId);
        } // ends: if

        PricingExceptionRequest approved = requestRepository
                .findFirstByApplicationIdAndStatusOrderByDecidedAtDesc(normalizedAppId, RequestStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No approved pricing exception found for application: " + normalizedAppId));

        return new ApprovedDiscountResponse(
                approved.getApplicationId(),
                approved.getRequestedDiscountBps(),
                approved.getId(),
                approved.getDecidedAt(),
                approved.getDecidedBy());
    } // ends: getApprovedDiscount

    /**
     * Loads a pricing exception request or throws {@link ResourceNotFoundException}.
     *
     * @param id request UUID
     * @return persisted entity
     */
    private PricingExceptionRequest findRequestOrThrow(String id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pricing exception request not found: " + id));
    } // ends: findRequestOrThrow

    /**
     * Verifies the request is still {@code PENDING}; throws {@link ConflictException} if already decided.
     *
     * @param entity request entity to check
     */
    private void ensurePending(PricingExceptionRequest entity) {
        if (entity.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException(
                    "Pricing exception request '" + entity.getId()
                            + "' is immutable in status " + entity.getStatus());
        } // ends: if
    } // ends: ensurePending

    /**
     * Validates that the requested discount falls within configured {@code 1..maxDiscountBps} bounds.
     *
     * @param discountBps requested discount in basis points
     */
    private void validateDiscountRange(int discountBps) {
        int maxBps = pricingProperties.maxDiscountBps();
        if (discountBps < 1 || discountBps > maxBps) {
            throw new BadRequestException(
                    "requestedDiscountBps must be between 1 and " + maxBps + " bps");
        } // ends: if
    } // ends: validateDiscountRange

    /**
     * Computes a SHA-256 hex digest over normalized creation payload fields for idempotency checks.
     *
     * @param applicationId normalized application ID
     * @param discountBps requested discount bps
     * @param reason normalized reason text
     * @return lowercase hex-encoded SHA-256 hash
     */
    private String hashCreatePayload(String applicationId, int discountBps, String reason) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String canonical = applicationId + "|" + discountBps + "|" + reason;
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        } // ends: try-catch
    } // ends: hashCreatePayload

    /**
     * Serializes a {@link PricingExceptionResponse} to JSON for idempotency persistence.
     *
     * @param response response DTO to serialize
     * @return JSON string
     */
    private String serializeResponse(PricingExceptionResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize idempotent response", ex);
        } // ends: try-catch
    } // ends: serializeResponse

    /**
     * Deserializes a stored idempotent response JSON payload back into {@link PricingExceptionResponse}.
     *
     * @param json stored JSON string
     * @return reconstructed response DTO
     */
    private PricingExceptionResponse deserializeResponse(String json) {
        try {
            return objectMapper.readValue(json, PricingExceptionResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize idempotent response", ex);
        } // ends: try-catch
    } // ends: deserializeResponse
} // ends: class
