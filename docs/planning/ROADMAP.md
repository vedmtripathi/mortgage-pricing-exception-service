# Specification-Driven Delivery Roadmap

This service was built incrementally from [specs/spec.md](../../specs/spec.md) and [AGENTS.md](../../AGENTS.md) across clearly gated engineering milestones.

```mermaid
flowchart LR
    P1["Phase 1: Spec & Schema Foundation"] --> P2["Phase 2: Core Invariants & REST API"]
    P2 --> P3["Phase 3: Integration Tests & Static UI"]
    P3 --> P4["Phase 4: GitOps, Docker, AWS & Runbook"]
```

## Milestones & Acceptance Gates

| Phase | Deliverable Scope | Governing Spec / ADR | Verification Gate |
|---|---|---|---|
| **Phase 1 — Foundation & Data Model** | Maven build (`pom.xml`), `application.yml`, Flyway `V1__init_schema.sql` & `V2__seed_data.sql`, JPA entities & repositories | [spec.md](../../specs/spec.md) §2, §5 | Flyway migration + Hibernate `ddl-auto: validate` |
| **Phase 2 — Transactional Rules & OpenAPI** | `PricingExceptionService`, `UserAuthService`, `GlobalExceptionHandler` (`ProblemDetail`), OpenAPI-first `*Api` interfaces + controllers | [spec.md](../../specs/spec.md) §3–§4, [ADR-001](../adr/001-revision-and-approval-integrity.md), [ADR-002](../adr/002-idempotency-and-audit-trail.md) | `.\mvnw.cmd test-compile` + `/v3/api-docs` schema check |
| **Phase 3 — Deterministic Validation & UI** | 7 `@SpringBootTest` + `MockMvc` scenarios, zero-build Console UI (`index.html`), read-only `PricingAdvisoryService` & Talk-Back `.ics` Copilot | [AGENTIC_SDLC.md](../architecture/AGENTIC_SDLC.md) | `.\mvnw.cmd test` (7/7 passing) |
| **Phase 4 — Operational & Cloud Readiness** | `run.sh` / `run.bat`, Docker Compose, GitOps (`gitops/`), AWS SAM + SnapStart (`template.yaml`), Runbook (`RUNBOOK.md`, `runbook.html`) | [ADR-003](../adr/003-aws-serverless-readiness.md), [AGENTIC_AWS_ARCHITECTURE.md](../architecture/AGENTIC_AWS_ARCHITECTURE.md), [RUNBOOK.md](../operations/RUNBOOK.md) | GitOps property binding assertion + static asset checks |

## Next Steps for Production Hardening
1. Replace `X-User-Id` header lookup with Spring Security OAuth2/JWT principal mapping (`RM`, `REVIEWER`, `INTERNAL`).
2. Add a PostgreSQL partial unique index `UNIQUE (application_id) WHERE status = 'APPROVED'` in a `V3__...` migration.
3. Add TTL cleanup and unique-constraint race handling for `idempotency_records`.
4. Connect `PricingAdvisoryService` / `PricingAssistantService` to Amazon Bedrock + DynamoDB isolated session memory per [AGENTIC_AWS_ARCHITECTURE.md](../architecture/AGENTIC_AWS_ARCHITECTURE.md).
