# ADR-004: Modular Monolith, Service Integration, HTTP Clients, and Production Hardening

- **Status**: Accepted
- **Date**: 2026-12-07

## Context
As the Mortgage Pricing Exception Service moves from a local/exercise deployment toward an enterprise production ecosystem, two architectural questions arise:
1. Should the service remain a **Modular Monolith** or be split into **Microservices**?
2. How should downstream services (such as the Mortgage Application Workflow) integrate with this service—using synchronous HTTP clients (`RestTemplate`, `RestClient`, `WebClient` / reactive programming) or asynchronous events—and what else is required to make the system end-to-end production grade?

---

## Decision 1: Modular Monolith Now, Split Only on Concrete Triggers

We deliberately chose a **Modular Monolith** with strict internal package boundaries (`api`, `service`, `domain`, `repository`, `exception`, `config`, `lambda`):

- **ACID Transactional Integrity**: `PricingExceptionService.create()` and `decide()` atomically update `pricing_exception_requests`, append to `pricing_exception_history`, and persist `idempotency_records` inside a single `@Transactional` boundary. Splitting these into separate microservices would force distributed sagas / 2PC complexity for zero current gain.
- **Operational Simplicity**: Runs locally via a single command (`run.bat` / `./run.sh` / Docker) without multi-service orchestration, Kafka, or service discovery.

### When to Split into Microservices
1. **Asymmetric Compute Scaling**: Offloading LLM/RAG copilot inference (`PricingAdvisoryService` / Amazon Bedrock) into a separate serverless function/service from core transactional writes (already mapped in [AGENTIC_AWS_ARCHITECTURE.md](../architecture/AGENTIC_AWS_ARCHITECTURE.md)).
2. **Team Autonomy & Release Cadence**: When Request Origination (RM), Underwriting/Approval, and Enterprise Audit Ledger are owned by independent squads.
3. **Shared Enterprise Platform Services**: Replacing local `app_users` with a central IdP (OIDC/Cognito/Keycloak) or streaming audit logs into an enterprise compliance warehouse.

---

## Decision 2: Service-to-Service Communication & HTTP Client Choice

Currently, this service is an **inbound REST provider** and makes **no outbound HTTP calls** (so `RestTemplate` / `WebClient` / `RestClient` are not needed inside this service). Downstream workflows consume approved discounts via synchronous pull (`GET /api/v1/applications/{applicationId}/approved-discount`).

### Choosing Between `RestTemplate`, `RestClient`, and `WebClient` (Reactive)

| Option | Programming Model | Verdict for This Stack (Java 21 + Spring Boot 3.3 + JPA/JDBC) |
|---|---|---|
| **`RestTemplate`** | Blocking, legacy template API | **Avoid for new code** (in maintenance mode; superseded by `RestClient`). |
| **`RestClient` + Java 21 Virtual Threads** | Blocking fluent API (`spring.threads.virtual.enabled=true`) | **Recommended default** for Spring MVC + JPA/JDBC services. Gives `WebClient`-style fluent ergonomics and high I/O concurrency via Virtual Threads without reactive complexity or blocking-driver mismatches. |
| **`WebClient` (Spring WebFlux)** | Non-blocking, reactive (`Mono`/`Flux`) | **Use only for end-to-end reactive pipelines** (R2DBC, SSE/streaming, high-fanout API gateways). Pairing WebFlux with blocking JDBC/JPA sacrifices reactive scalability unless isolated on bounded thread pools. |

### Sync REST Pull vs. Async Transactional Outbox
- **Sync REST Pull (`RestClient`)**: Best when generating a binding loan offer and strong read-your-writes consistency is mandatory; requires tight timeouts, retries with backoff, and a circuit breaker.
- **Async Event-Driven (`Transactional Outbox` + Kafka / EventBridge)**: Write `PricingExceptionApproved` / `PricingExceptionDeclined` to an `outbox_events` table in the same DB transaction as `decide()`, then relay asynchronously. Eliminates temporal coupling, at the cost of eventual consistency and consumer idempotency.
- **Production Hybrid**: Use **Transactional Outbox → Events** for downstream cache synchronization/notifications, and **Sync REST Pull** as the authoritative fallback during final offer lock.

---

## Future Scope: End-to-End Production-Grade Hardening

1. **API Rate Limiting & Resilience**:
   - Enforce per-caller / per-IP token-bucket **Rate Limiting** (API Gateway usage plans, Redis-backed Bucket4j, or WAF rules) to protect write endpoints (`POST`, `PUT`, `/decision`) from abuse or retry storms.
   - Add **Resilience4j** timeouts, bulkheads, and circuit breakers on downstream/external calls (e.g., RDS, OIDC IdP, or Bedrock).
2. **Zero-Trust Auth & Authorization**:
   - Replace `X-User-Id` header lookup with Spring Security OAuth2 Resource Server (JWT validation, scoped claims for `RM`, `REVIEWER`, `INTERNAL`, and mTLS / client credentials for service-to-service calls).
3. **Database & Concurrency Hardening**:
   - Migrate H2 to Amazon RDS PostgreSQL (via RDS Proxy) and add a partial unique index `UNIQUE (application_id) WHERE status = 'APPROVED'` via Flyway `V3`.
   - Add TTL eviction and `DataIntegrityViolationException` race handling on `idempotency_records`.
4. **Observability & SRE Controls**:
   - Emit **OpenTelemetry** traces (`traceparent`), structured JSON logs with correlation/request IDs, **Micrometer/Prometheus** metrics (e.g., `409 Conflict` rate, approval turnaround SLA, idempotency replay ratio), and Kubernetes/Lambda Actuator readiness probes.
5. **Event-Driven Outbox & Audit Streaming**:
   - Add `outbox_events` + Dead-Letter Queue (DLQ) replay tooling for guaranteed downstream event delivery.
