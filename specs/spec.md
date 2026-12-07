# Mortgage Pricing Exception Service — Specification

## 1. Purpose
Provide a small, reliable internal service that allows Relationship Managers (RMs) to request mortgage interest-rate discounts (in basis points), authorised Reviewers to approve or decline requests, internal users to inspect status and full decision history, and the mortgage application workflow to retrieve approved discounts—while preventing duplicate creation on retries and race conditions during review.

## 2. Domain & Roles
- **Mortgage Application**: Existing application identified by `applicationId` (seeded in local DB).
- **Pricing Exception Request**:
  - `id`: UUID or string ID
  - `applicationId`: reference to mortgage application
  - `requestedDiscountBps`: integer (> 0 and <= max allowed bps, e.g., 1..250)
  - `reason`: non-empty string
  - `status`: `PENDING` | `APPROVED` | `DECLINED`
  - `version`: integer (starts at `1`, increments on every `PENDING` revision)
  - `createdBy`, `createdAt`, `updatedAt`
  - Decision metadata (when decided): `decidedBy`, `decidedAt`, `decisionComment`
- **Roles** (represented via `X-User-Id` header mapped to seeded users for local simplicity):
  - `RM`: can create requests, view requests/history, and revise discount while `status == PENDING`.
  - `REVIEWER`: can approve or decline a `PENDING` request and view requests/history.
  - Any authenticated internal user can read requests, history, and approved discount for an application.

## 3. Core Business Rules & Invariants
1. **Revision vs. Exact-Request Approval**:
   - While `status == PENDING`, an RM may update `requestedDiscountBps` (and optionally `reason`). Each edit increments `version` (`1 -> 2 -> ...`) and appends a `REVISED` entry to history.
   - Once `status` is `APPROVED` or `DECLINED`, the request is **immutable**—editing or re-deciding must return `409 Conflict`.
   - Approval/decline requires `expectedVersion` (or `If-Match` version). If the current `version != expectedVersion` (e.g., RM revised while reviewer was viewing), return `409 Conflict` so a reviewer never unknowingly approves a changed discount.
2. **Idempotent Creation**:
   - `POST /api/v1/pricing-exceptions` requires `Idempotency-Key` header.
   - Same `Idempotency-Key` + identical payload -> return the original response (`201 Created` or stored result) without creating a duplicate request.
   - Same `Idempotency-Key` + different payload -> return `409 Conflict`.
3. **Append-Only Audit History**:
   - Every state transition (`CREATED`, `REVISED`, `APPROVED`, `DECLINED`) is recorded in an append-only history log with `actorId`, `actorRole`, `timestamp`, `version`, `discountBps`, and notes/reason.
4. **Downstream Mortgage Application Lookup**:
   - `GET /api/v1/applications/{applicationId}/approved-discount` returns the active approved discount (`approvedDiscountBps`, `requestId`, `approvedAt`, `decidedBy`) if an `APPROVED` request exists for that application; otherwise `404 Not Found` (or clear status).

## 4. API Endpoints (REST / JSON)
- `POST /api/v1/pricing-exceptions` (Headers: `X-User-Id`, `Idempotency-Key`)
- `GET /api/v1/pricing-exceptions/{id}` (Header: `X-User-Id`)
- `PUT /api/v1/pricing-exceptions/{id}` (Headers: `X-User-Id`, `If-Match` or body `expectedVersion`)
- `POST /api/v1/pricing-exceptions/{id}/decision` (Header: `X-User-Id`) — body: `{ "decision": "APPROVED" | "DECLINED", "expectedVersion": 1, "comment": "..." }`
- `GET /api/v1/pricing-exceptions/{id}/history` (Header: `X-User-Id`)
- `GET /api/v1/applications/{applicationId}/approved-discount` (Header: `X-User-Id`)
- `GET /api/v1/pricing-exceptions` (optional filter by `applicationId` or `status` for UI/inspection)

## 5. Local Run & Seed Data
- Runs locally with `./mvnw spring-boot:run` using an in-memory H2 database + Flyway migrations.
- Seeded data includes sample mortgage applications (`APP-1001`, `APP-1002`, `APP-1003`), sample users (`rm.anna` as `RM`, `reviewer.erik` as `REVIEWER`), and sample requests in different states (`PENDING`, `APPROVED`, `DECLINED`).
