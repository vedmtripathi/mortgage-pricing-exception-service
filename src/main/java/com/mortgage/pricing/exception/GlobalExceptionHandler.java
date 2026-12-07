package com.mortgage.pricing.exception;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Global REST exception handler translating domain, validation, binding, and optimistic-locking
 * failures into RFC 7807/9457 {@link ProblemDetail} ({@code application/problem+json}) payloads.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Handles missing or unknown caller identity ({@code 401 Unauthorized}).
     *
     * @param ex unauthorized exception
     * @return {@code 401} problem detail response
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ProblemDetail> handleUnauthorized(UnauthorizedException ex) {
        return problemResponse(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "unauthorized");
    } // ends: handleUnauthorized

    /**
     * Handles role authorization failures ({@code 403 Forbidden}).
     *
     * @param ex forbidden exception
     * @return {@code 403} problem detail response
     */
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(ForbiddenException ex) {
        return problemResponse(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage(), "forbidden");
    } // ends: handleForbidden

    /**
     * Handles missing applications, requests, or approved discounts ({@code 404 Not Found}).
     *
     * @param ex not-found exception
     * @return {@code 404} problem detail response
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex) {
        return problemResponse(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "not-found");
    } // ends: handleNotFound

    /**
     * Handles idempotency mismatches, stale versions, terminal immutability, and duplicate approvals ({@code 409 Conflict}).
     *
     * @param ex conflict exception
     * @return {@code 409} problem detail response
     */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ProblemDetail> handleConflict(ConflictException ex) {
        return problemResponse(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "conflict");
    } // ends: handleConflict

    /**
     * Maps concurrent JPA {@code @Version} write collisions to {@code 409 Conflict}.
     *
     * @param ex JPA optimistic locking exception
     * @return {@code 409} problem detail response
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        return problemResponse(
                HttpStatus.CONFLICT,
                "Conflict",
                "The pricing exception request was modified concurrently. Please reload and retry.",
                "concurrent-modification");
    } // ends: handleOptimisticLock

    /**
     * Handles malformed headers, missing required fields, or out-of-range discounts ({@code 400 Bad Request}).
     *
     * @param ex bad-request exception
     * @return {@code 400} problem detail response
     */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ProblemDetail> handleBadRequest(BadRequestException ex) {
        return problemResponse(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "bad-request");
    } // ends: handleBadRequest

    /** {@inheritDoc} */
    @Override
    protected ResponseEntity<Object> handleServletRequestBindingException(
            ServletRequestBindingException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        String detail = ex instanceof MissingRequestHeaderException missing
                ? "Required header '" + missing.getHeaderName() + "' is missing"
                : ex.getMessage();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setTitle("Bad Request");
        problem.setType(URI.create("urn:mortgage-pricing:error:missing-header"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    } // ends: handleServletRequestBindingException

    /** {@inheritDoc} */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Invalid value for parameter '" + ex.getPropertyName() + "'");
        problem.setTitle("Invalid Parameter");
        problem.setType(URI.create("urn:mortgage-pricing:error:invalid-parameter"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    } // ends: handleTypeMismatch

    /** {@inheritDoc} */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed for request payload");
        problem.setTitle("Validation Failed");
        problem.setType(URI.create("urn:mortgage-pricing:error:validation-failed"));
        // Collect per-field Bean Validation errors so UI and API callers can display actionable messages
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> Map.of(
                        "field", err.getField(),
                        "message", err.getDefaultMessage() != null ? err.getDefaultMessage() : "invalid"))
                .toList();
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    } // ends: handleMethodArgumentNotValid

    /**
     * Builds a uniform {@code application/problem+json} response.
     *
     * @param status HTTP status
     * @param title short problem title
     * @param detail human-readable explanation
     * @param code URN suffix identifying the error category
     * @return formatted {@link ResponseEntity}
     */
    private ResponseEntity<ProblemDetail> problemResponse(
            HttpStatus status, String title, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("urn:mortgage-pricing:error:" + code));
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    } // ends: problemResponse
} // ends: class
