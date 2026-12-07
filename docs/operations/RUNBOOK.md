# Mortgage Pricing Exception Service — Operations Runbook & Confluence Architecture Guide

> **Confluence Import Tip:** This document is formatted in standard GitHub/Confluence-compatible Markdown. Paste directly into a Confluence page (or use Confluence's **Markdown / Mermaid** macro for the diagrams below).

| Metadata | Value |
|---|---|
| **Service Name** | `mortgage-pricing-exception-service` |
| **Runtime & Stack** | Java 21, Spring Boot 3.3.6, Spring Data JPA, Flyway, H2 (Local) / PostgreSQL (AWS) |
| **Default Local Port** | `8080` |
| **Web UI / Swagger / H2** | `http://localhost:8080/` · `/swagger-ui.html` · `/h2-console` |
| **Config Source of Truth** | GitOps (`gitops/config/base` + `gitops/config/environments/{local,dev,prod}`) |
| **Automated Test Gate** | `.\mvnw.cmd test` (7 `@SpringBootTest` + `MockMvc` integration tests) |

---

## 1. Visual Architecture Overview (Napkin AI Diagram)

![Mortgage Pricing Exception Service Architecture](../images/pricing-architecture-napkin.png)

---

## 2. Component Design & Layering

```mermaid
flowchart LR
    UI["Static Web UI (index.html) / API Clients"] -->|X-User-Id, Idempotency-Key, If-Match| API["API Interfaces & Controllers (/api/v1/*)"]
    API --> AUTH["UserAuthService (RM / REVIEWER / INTERNAL)"]
    API --> CORE["PricingExceptionService (Write + History + Idempotency)"]
    API --> ADV["PricingAdvisoryService (Read-Only Policy Bands)"]
    API --> COPILOT["PricingAssistantService (Read-Only Talk-Back & .ics)"]
    CORE --> DB[("H2 / RDS PostgreSQL + Flyway V1/V2")]
    ADV --> DB
    COPILOT --> ADV
    GITOPS["GitOps YAML (gitops/config/*)"] -->|spring.config.import / K8s ConfigMap| CORE
    GITOPS --> ADV
```

### Key Design Boundaries
- **API Contract Separation**: All Swagger/OpenAPI annotations and HTTP bindings live in `PricingExceptionApi`, `ApplicationApi`, `UserApi`, and `AssistantApi`; controllers hold only delegation and HTTP header/ETag handling.
- **Transactional Invariants**: `PricingExceptionService` enforces idempotency (`idempotency_records`), `PENDING`-only revisions (`version += 1`), optimistic decision locking (`expectedVersion` / `If-Match`), terminal immutability (`APPROVED`/`DECLINED`), and append-only audit history (`pricing_exception_history`).
- **Read-Only Advisory & Copilot Isolation**: `PricingAdvisoryService` and `PricingAssistantService` run strictly under `@Transactional(readOnly = true)` and cannot mutate workflow state (`advisoryOnly = true`, `requiresHumanReviewer = true`).

---

## 3. End-to-End Swimlane Sequence (Actors & System Flow)

```mermaid
sequenceDiagram
    autonumber
    actor RM as RM (rm.anna)
    participant API as REST API + Auth
    participant Svc as PricingExceptionService
    participant Adv as Advisory / Copilot (Read-Only)
    participant DB as Database (H2 / Postgres)
    actor Rev as Reviewer (reviewer.erik)
    actor Flow as Mortgage Workflow (viewer.sara)

    RM->>API: POST /api/v1/pricing-exceptions (Idempotency-Key, APP-1001, 35 bps)
    API->>Svc: Verify role == RM & check Idempotency-Key hash
    Svc->>DB: Insert PENDING (v1) + CREATED history + idempotency record
    API-->>RM: 201 Created (ETag: "1")

    Note over RM,DB: Retry with same Idempotency-Key & payload replays 201; changed payload returns 409

    RM->>API: PUT /api/v1/pricing-exceptions/{id} (55 bps, expectedVersion=1)
    API->>Svc: Verify RM & status == PENDING
    Svc->>DB: Update discount=55, version=2 + append REVISED history
    API-->>RM: 200 OK (ETag: "2")

    Rev->>API: GET /api/v1/pricing-exceptions/{id}/advisory
    API->>Adv: Assess against GitOps policy bands & precedents
    Adv->>DB: Read-only query (application base rate + decided requests)
    Adv-->>Rev: 200 OK (policyBand, effectiveRateBps, advisoryOnly=true)

    alt Stale Review Attempt (expectedVersion = 1)
        Rev->>API: POST /decision (APPROVED, expectedVersion=1)
        API-->>Rev: 409 Conflict (ProblemDetail: Stale review version)
    else Current Review (expectedVersion = 2)
        Rev->>API: POST /decision (APPROVED, expectedVersion=2)
        Svc->>DB: Set status=APPROVED, decidedBy, decidedAt + append APPROVED history
        API-->>Rev: 200 OK (ETag: "2")
    end

    Flow->>API: GET /api/v1/applications/APP-1001/approved-discount
    API-->>Flow: 200 OK (approvedDiscountBps=55, requestId, approvedAt, decidedBy)
```

---

## 4. Core Decision & Concurrency Flowchart

```mermaid
flowchart TD
    Start(["Incoming Request"]) --> Auth{"X-User-Id valid?"}
    Auth -- No --> E401["401 Unauthorized (ProblemDetail)"]
    Auth -- Yes --> Op{"Operation Type"}

    Op -- "POST Create" --> RoleRM1{"Role == RM?"}
    RoleRM1 -- No --> E403["403 Forbidden"]
    RoleRM1 -- Yes --> Idem{"Idempotency-Key exists?"}
    Idem -- "Yes + Hash Match" --> R201["201 Created (Replay Stored Response)"]
    Idem -- "Yes + Hash Mismatch" --> E409a["409 Conflict (Payload Mismatch)"]
    Idem -- No --> SaveNew["Save PENDING v1 + CREATED History + Idempotency"] --> C201["201 Created"]

    Op -- "PUT Revise / POST Decision" --> Terminal{"Status == PENDING?"}
    Terminal -- No --> E409b["409 Conflict (Immutable Request)"]
    Terminal -- Yes --> VerMatch{"version == expectedVersion?"}
    VerMatch -- No --> E409c["409 Conflict (Stale Version)"]
    VerMatch -- Yes --> Mutate["Apply Revision (v+1) or Decision + Append History"] --> OK200["200 OK"]
```

---

## 5. GitOps Configuration & Environment Matrix

Configuration is imported automatically by [application.yml](../../src/main/resources/application.yml) via `spring.config.import`:
1. `optional:file:./gitops/config/base/pricing-config.yml`
2. `optional:file:./gitops/config/environments/${APP_ENV:local}/pricing-config.yml`
3. `optional:file:${GITOPS_CONFIG_FILE:/config/pricing-config.yml}`

| Setting | `local` / `dev` (GitOps) | `prod` (GitOps) | Notes |
|---|---|---|---|
| `app.pricing.max-discount-bps` | `250` | `200` | Enforced on `create` and `revise` |
| `app.pricing.standard-band-max-bps` | `50` | `40` | Advisory `STANDARD_RETENTION_BAND` threshold |
| `app.pricing.elevated-band-max-bps` | `125` | `100` | Advisory `ELEVATED_EXCEPTION_BAND` threshold |
| `spring.h2.console.enabled` | `true` | `false` | Disabled in production and AWS profile |
| `spring.jpa.properties.hibernate.format_sql` | `true` | `false` | Reduced log overhead in production |

---

## 6. Operational Runbook Procedures

### 6.1 Local Startup & Verification
```powershell
# 1. Run full integration test suite (Flyway + Hibernate validate + 7 MockMvc tests)
.\mvnw.cmd test

# 2. Start locally with default GitOps environment (local)
.\mvnw.cmd spring-boot:run

# 3. Optional: switch GitOps environment to prod
$env:APP_ENV = "prod"; .\mvnw.cmd spring-boot:run
```

### 6.2 Docker Startup
```bash
docker compose -f docker/docker-compose.yml up --build
```
- Verify UI: `http://localhost:8080/`
- Verify Swagger UI: `http://localhost:8080/swagger-ui.html`
- Verify H2 Console (`local` only): `http://localhost:8080/h2-console` (`jdbc:h2:mem:pricingdb`, user `sa`, blank password)

### 6.3 AWS Serverless Packaging & Deployment
```powershell
.\mvnw.cmd package -Paws
sam deploy --guided
```
- Uses [StreamLambdaHandler.java](../../src/main/java/com/mortgage/pricing/lambda/StreamLambdaHandler.java), [application-aws.yml](../../src/main/resources/application-aws.yml), and [template.yaml](../../template.yaml) with SnapStart (`PublishedVersions`) and RDS Proxy PostgreSQL parameters.

### 6.4 Incident & Error Triage (`ProblemDetail` Reference)

| HTTP Status | Likely Cause | Operator / Caller Action |
|---|---|---|
| `400 Bad Request` | Missing `Idempotency-Key`, missing `expectedVersion` on decision, malformed `If-Match`, or discount outside `1..maxDiscountBps` | Inspect `detail` and `errors[]` in `application/problem+json`; fix request headers/payload |
| `401 Unauthorized` | Missing or unknown `X-User-Id` header | Supply a valid seeded user (`rm.anna`, `reviewer.erik`, `viewer.sara`) |
| `403 Forbidden` | Role mismatch (e.g., `REVIEWER` calling `POST`/`PUT`, or `RM` calling `/decision`) | Use correct persona for the operation |
| `404 Not Found` | Unknown `applicationId`, `requestId`, or no `APPROVED` discount for application | Verify IDs via `GET /api/v1/applications` or `GET /api/v1/pricing-exceptions` |
| `409 Conflict` | `Idempotency-Key` reused with altered payload, stale `expectedVersion`, mutation on `APPROVED`/`DECLINED`, or duplicate `APPROVED` for same app | Reload latest request (`GET /api/v1/pricing-exceptions/{id}`) and retry only if still `PENDING` |
