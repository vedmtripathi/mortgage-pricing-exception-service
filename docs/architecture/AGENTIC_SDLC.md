# Agentic SDLC & Grounded AI Architecture Notes

## 1. Spec-Driven Agentic SDLC (Build-Time)
This service was built incrementally from a single source of truth ([specs/spec.md](../../specs/spec.md)) and repository guardrails ([AGENTS.md](../../AGENTS.md)):
1. **Foundation & Schema Validation**: Configured Maven (`pom.xml`), H2, Flyway, and Hibernate `ddl-auto: validate` (`application.yml`), followed by Flyway DDL and seed migrations (`V1__init_schema.sql`, `V2__seed_data.sql`).
2. **Domain & Persistence**: Mapped JPA entities and Spring Data repositories in `com.mortgage.pricing.domain` and `com.mortgage.pricing.repository`, verified against Flyway schema via Hibernate validation.
3. **Service & API Layer**: Implemented transactional business rules, `ProblemDetail` error handling (`GlobalExceptionHandler`), role checks (`UserAuthService`), read-only advisory (`PricingAdvisoryService`), and REST controllers (`PricingExceptionController`, `ApplicationController`, `UserController`).
4. **Verification & Lightweight UI**: Added `@SpringBootTest` + `MockMvc` integration tests and a zero-build static UI (`src/main/resources/static/index.html`).

## 2. Grounded Agentic / Decision-Support Design (Runtime)
Applying lessons from **ontology-grounded, least-privilege agentic systems**, the service exposes a strictly read-only reviewer copilot endpoint (`GET /api/v1/pricing-exceptions/{id}/advisory`) via `PricingAdvisoryService`:
- **Problem Addressed**: Reviewers manually cross-check each requested discount against the loan's base rate, margin/policy tiers, and prior approved/declined precedents before deciding.
- **Grounded Source-of-Record Calculation (No Hallucination)**: Instead of letting an ungrounded LLM invent rates or policy judgments, `PricingAdvisoryService` runs in `@Transactional(readOnly = true)` against `mortgage_applications` and `pricing_exception_requests` to compute deterministic metrics (`effectiveRateBps = baseRateBps - requestedDiscountBps`, `policyBand`, `recommendation`, and closest historical `precedentRequestId`).
- **Hard Ownership & Mutation Boundary**: `PricingAdvisoryService` has zero repository write methods and no access to `PricingExceptionHistoryRepository` or `IdempotencyRecordRepository`. State transitions remain gated exclusively behind `REVIEWER` role authorization and `expectedVersion` optimistic concurrency checks (`advisoryOnly = true`, `requiresHumanReviewer = true`).

## 3. Deterministic Verification & Controls
AI-generated code and advisory logic were never trusted by inspection alone; every invariant is gated on deterministic checks:
- **Schema Integrity**: Flyway migrations + Hibernate `ddl-auto: validate` execute on every Spring Boot startup/test run.
- **Behavioral Verification**: `PricingExceptionIntegrationTest` (`.\mvnw.cmd test`) asserts HTTP status codes, headers (`Location`, `ETag`), `ProblemDetail` payloads, database row counts, advisory read-only grounding, and chronological audit history across 6 integration tests.
- **Guardrails via `AGENTS.md`**: Enforces package structure, Java 21 / Spring Boot 3.3.6 stack, `ProblemDetail` errors, static UI without Node/npm, and automated repository-wide checks for disallowed vendor/client branding.

## 4. Remaining Risks & Production Gaps
- **Authentication**: `X-User-Id` header lookup against `app_users` is a local simulation; production requires OAuth2/JWT (Spring Security) with verified principal claims.
- **Concurrent Idempotency Races**: Under simultaneous requests with the same `Idempotency-Key`, a primary-key constraint violation could occur before `findById` sees the row; production should catch `DataIntegrityViolationException` or acquire a short-lived lock/record first.
- **Single-Approval Constraint**: Currently enforced in `PricingExceptionService.decide` and JPA `@Version`; production databases should add a partial unique index on `(application_id)` where `status = 'APPROVED'`.
- **Advisory Policy Drift & Prompt-Injection Surface**: Policy band thresholds (`50 bps`, `125 bps`) should move to versioned configuration/rules in production; if an LLM is later added to summarize free-text `reason` or `decisionComment` fields, untrusted text must be sandboxed against prompt injection and never allowed to alter computed rates or trigger `POST .../decision`.
