# ADR-001: Revision Integrity, Optimistic Concurrency, and Post-Decision Immutability

- **Status**: Accepted
- **Date**: 2026-12-06

## Context
A Relationship Manager (RM) may revise the requested mortgage interest-rate discount while a pricing exception request is still under review (`PENDING`). Meanwhile, a Reviewer inspecting an earlier snapshot in the UI or via API must never unknowingly approve or decline a modified discount. Once a decision is reached (`APPROVED` or `DECLINED`), downstream mortgage application processing and audit compliance require the decided record to remain immutable.

## Decision
1. **Explicit Business Version (`version`) + JPA Lock (`lock_version`)**:
   - Every `PricingExceptionRequest` starts with `status = PENDING` and `version = 1`.
   - Each RM revision via `PUT /api/v1/pricing-exceptions/{id}` updates `requestedDiscountBps` (and optional `reason`), increments `version` (`version += 1`), and emits an `ETag` (`"<version>"`).
   - `PricingExceptionRequest` also carries a JPA `@Version` column (`lock_version`) to guard against concurrent database writes (`ObjectOptimisticLockingFailureException` mapped to `409 Conflict`).
2. **Required `expectedVersion` on Review Decisions**:
   - `POST /api/v1/pricing-exceptions/{id}/decision` requires `expectedVersion` in the request body or via the `If-Match` HTTP header (missing both returns `400 Bad Request`).
   - If `entity.getVersion() != expectedVersion`, `PricingExceptionService.decide` rejects the decision with `409 Conflict` (`application/problem+json`).
3. **Terminal Immutability & Single Approved Discount per Application**:
   - Once `status` transitions to `APPROVED` or `DECLINED`, any subsequent revision (`PUT`) or re-decision (`POST .../decision`) fails with `409 Conflict`.
   - Approving a request when the same `applicationId` already has an `APPROVED` request also returns `409 Conflict`.

## Consequences
- **Positive**: Eliminates lost updates and stale-approval race conditions; guarantees downstream `GET /api/v1/applications/{applicationId}/approved-discount` always reads an unambiguous, immutable decision.
- **Trade-off**: Clients must supply `expectedVersion` (or `If-Match`) when submitting decisions and handle `409 Conflict` by reloading the latest version. In a multi-node production deployment, adding a partial unique index (e.g., PostgreSQL `UNIQUE (application_id) WHERE status = 'APPROVED'`) should complement the service-level check.
