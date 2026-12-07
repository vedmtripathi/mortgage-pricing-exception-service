# ADR-002: Idempotent Request Creation and Append-Only Audit Trail

- **Status**: Accepted
- **Date**: 2026-12-06

## Context
Network timeouts or client retries on `POST /api/v1/pricing-exceptions` could create duplicate pricing exception requests for the same mortgage application. In addition, internal governance requires an immutable chronological record of who requested, revised, approved, or declined every discount and when each transition occurred.

## Decision
1. **Idempotent `POST` via `Idempotency-Key` & Canonical Payload Hash**:
   - `POST /api/v1/pricing-exceptions` requires a non-blank `Idempotency-Key` header (`400 Bad Request` if missing/blank).
   - `PricingExceptionService.create` computes a SHA-256 hash over the normalized payload (`applicationId|requestedDiscountBps|reason`) and checks the `idempotency_records` table within the same database transaction:
     - **New key**: persists the `PricingExceptionRequest`, appends a `CREATED` entry to `pricing_exception_history`, stores `(idempotency_key, request_hash, request_id, response_status, response_body, created_at)` in `idempotency_records`, and returns `201 Created`.
     - **Existing key + matching `request_hash`**: returns the stored `PricingExceptionResponse` (`201 Created`) without inserting a duplicate request or history row.
     - **Existing key + different `request_hash`**: rejects the call with `409 Conflict` (`application/problem+json`).
2. **Append-Only Audit History (`pricing_exception_history`)**:
   - Every `CREATED`, `REVISED`, `APPROVED`, and `DECLINED` transition inserts a new row into `pricing_exception_history` with `request_id`, `event_type`, `actor_id`, `actor_role`, `occurred_at`, `version`, `discount_bps`, and `notes`.
   - No `UPDATE` or `DELETE` endpoints or repository operations exist for `PricingExceptionHistory`.

## Consequences
- **Positive**: Client retries are safe, accidental reuse of an `Idempotency-Key` with altered parameters is caught immediately (`409 Conflict`), and the audit trail preserves every intermediate revision even after final decision.
- **Trade-off**: `idempotency_records` grows unbounded in this local H2 setup; production deployments should add a TTL/cleanup job and scope uniqueness by `(actor_id, idempotency_key)` if multi-tenant isolation is needed.
