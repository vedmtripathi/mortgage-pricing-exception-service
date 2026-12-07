# Mortgage Pricing Exception Service

An internal service for managing mortgage interest-rate pricing exception requests: creation by Relationship Managers (RMs), approval/decline by authorised Reviewers, append-only audit history, retry-safe creation, and lookup of approved discounts for the mortgage application workflow.

## Quick Start (Local)
- **Prerequisites**: Java 21+ (Maven Wrapper `mvnw` / `mvnw.cmd` is included; no external DB or Docker required).
- **Run tests**:
  ```powershell
  .\mvnw.cmd test
  ```
- **Run service locally**:
  - Windows: `run.bat` (or `run.bat prod` for prod GitOps overrides)
  - Linux / macOS / Git Bash: `./run.sh` (or `./run.sh prod`)
  - Maven Wrapper directly: `.\mvnw.cmd spring-boot:run`
- **Run with Docker**: See [docker/DOCKER_README.md](docker/DOCKER_README.md) (`docker compose -f docker/docker-compose.yml up --build`).
- **GitOps Configuration**: Externalized under [gitops/](gitops/README.md) (`gitops/config/base` + `environments/{local,dev,prod}` + Kustomize/ArgoCD manifests) and imported automatically by [application.yml](src/main/resources/application.yml).
- **Local URLs**:
  - Web Console: `http://localhost:8080/`
  - Runbook & Architecture UI: `http://localhost:8080/runbook.html`
  - Swagger UI: `http://localhost:8080/swagger-ui.html`
  - H2 Console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:pricingdb`, user: `sa`, password: empty)

## Architecture & State Flow

```mermaid
flowchart LR
    UI["Static UI / Client"] -->|X-User-Id + Idempotency-Key| API["REST Controllers (/api/v1)"]
    API --> AUTH["UserAuthService (RM / REVIEWER / INTERNAL)"]
    API --> SVC["PricingExceptionService"]
    SVC --> DB[("H2 + Flyway: requests, history, idempotency, apps, users")]
```

```mermaid
stateDiagram-v2
    [*] --> PENDING: POST /pricing-exceptions (v1, CREATED)
    PENDING --> PENDING: PUT /pricing-exceptions/{id} (v+1, REVISED)
    PENDING --> APPROVED: POST /decision (expectedVersion == v, APPROVED)
    PENDING --> DECLINED: POST /decision (expectedVersion == v, DECLINED)
    APPROVED --> [*]: Immutable (409 on edit/re-decide)
    DECLINED --> [*]: Immutable (409 on edit/re-decide)
```

## Seeded Data
- **Users**: `rm.anna` (`RM`), `reviewer.erik` (`REVIEWER`), `viewer.sara` (`INTERNAL`)
- **Applications**: `APP-1001` (has seeded `PENDING` request `11111111-1111-1111-1111-111111111101`), `APP-1002` (has seeded `APPROVED` request `11111111-1111-1111-1111-111111111102`), `APP-1003` (has seeded `DECLINED` request `11111111-1111-1111-1111-111111111103`)

## API Examples (`curl`)

### 1. Create a Pricing Exception Request (RM only, Idempotent)
```bash
curl -s -X POST http://localhost:8080/api/v1/pricing-exceptions \
  -H "Content-Type: application/json" \
  -H "X-User-Id: rm.anna" \
  -H "Idempotency-Key: req-app1001-001" \
  -d '{"applicationId":"APP-1001","requestedDiscountBps":45,"reason":"Retention offer for multi-product customer"}'
```
Replaying the exact same command returns `201 Created` with the original response; reusing `req-app1001-001` with a different discount or reason returns `409 Conflict`.

### 2. Revise a `PENDING` Request (RM only, Increments `version`)
```bash
curl -s -X PUT http://localhost:8080/api/v1/pricing-exceptions/<REQUEST_ID> \
  -H "Content-Type: application/json" \
  -H "X-User-Id: rm.anna" \
  -d '{"requestedDiscountBps":55,"reason":"Updated after competitor counter-offer","expectedVersion":1}'
```

### 3. Approve or Decline with Optimistic Version Check (Reviewer only)
```bash
curl -s -X POST http://localhost:8080/api/v1/pricing-exceptions/<REQUEST_ID>/decision \
  -H "Content-Type: application/json" \
  -H "X-User-Id: reviewer.erik" \
  -d '{"decision":"APPROVED","expectedVersion":2,"comment":"LTV and income verified"}'
```
Sending `"expectedVersion": 1` after a revision returns `409 Conflict` (`application/problem+json`).

### 4. View Append-Only Audit History
```bash
curl -s http://localhost:8080/api/v1/pricing-exceptions/<REQUEST_ID>/history \
  -H "X-User-Id: viewer.sara"
```

### 5. Fetch Approved Discount for Downstream Workflow
```bash
curl -s http://localhost:8080/api/v1/applications/APP-1001/approved-discount \
  -H "X-User-Id: viewer.sara"
```

## Requirements Coverage

| Requirement | Status | Implementation Reference |
|---|---|---|
| RM creates a pricing exception request (`applicationId`, discount bps, reason) for an existing application | Implemented | `POST /api/v1/pricing-exceptions` ([PricingExceptionController.java](src/main/java/com/mortgage/pricing/api/PricingExceptionController.java), [PricingExceptionService.java](src/main/java/com/mortgage/pricing/service/PricingExceptionService.java)) |
| Authorised reviewer approves or declines with actor and timestamp | Implemented | `POST /api/v1/pricing-exceptions/{id}/decision` (`REVIEWER` role, records `decidedBy`, `decidedAt`, `decisionComment`) |
| Approved discount available to downstream mortgage application workflow | Implemented | `GET /api/v1/applications/{applicationId}/approved-discount` ([ApplicationController.java](src/main/java/com/mortgage/pricing/api/ApplicationController.java)) |
| Internal users can view request status, decision metadata, and history | Implemented | `GET /api/v1/pricing-exceptions`, `GET /api/v1/pricing-exceptions/{id}`, `GET /api/v1/pricing-exceptions/{id}/history` |
| Duplicate prevention on upstream timeout retries | Implemented | `Idempotency-Key` header + `idempotency_records` SHA-256 payload check (`201` replay on match, `409 Conflict` on payload mismatch) |
| Stakeholder tension: RM edits vs. approval applies strictly to reviewed request | Implemented | Revisions allowed only while `PENDING` (increments `version`), decisions require `expectedVersion` / `If-Match` (`409` on stale version), decided requests are immutable (`409`); see [ADR-001](docs/adr/001-revision-and-approval-integrity.md) |
| Easy local run without external/paid infrastructure + realistic seed data | Implemented | `.\mvnw.cmd spring-boot:run`, H2 in-memory + Flyway (`V1__init_schema.sql`, `V2__seed_data.sql`), Swagger UI, and [Docker setup](docker/DOCKER_README.md) |
| Automated validation of core rules and edge cases | Implemented | 7 `@SpringBootTest` + `MockMvc` integration tests in [PricingExceptionIntegrationTest.java](src/test/java/com/mortgage/pricing/PricingExceptionIntegrationTest.java) |
| Concise documentation, ADRs, diagrams, production trade-offs, and time spent | Implemented | `README.md`, `docs/adr/001`–`003`, [ROADMAP.md](docs/planning/ROADMAP.md), and [AGENTIC_SDLC.md](docs/architecture/AGENTIC_SDLC.md) |
| Bonus: Grounded Agentic SDLC notes & read-only advisory endpoint (`GET /api/v1/pricing-exceptions/{id}/advisory`) | Implemented | [AGENTIC_SDLC.md](docs/architecture/AGENTIC_SDLC.md), [PricingAdvisoryService.java](src/main/java/com/mortgage/pricing/service/PricingAdvisoryService.java) |
| Bonus: Simple UI + Runbook Web Page | Implemented | [index.html](src/main/resources/static/index.html), [runbook.html](src/main/resources/static/runbook.html) |

## Documentation Index

| Group | Document | Purpose |
|---|---|---|
| **Specification & Planning** | [specs/spec.md](specs/spec.md) | Canonical domain rules, invariants, and API contract |
| **Specification & Planning** | [docs/planning/ROADMAP.md](docs/planning/ROADMAP.md) | Phased spec-driven delivery milestones & production roadmap |
| **Specification & Planning** | [docs/planning/TIME_ESTIMATE.md](docs/planning/TIME_ESTIMATE.md) | Honest module-by-module effort breakdown |
| **Architecture Decision Records** | [ADR-001](docs/adr/001-revision-and-approval-integrity.md) | Revision integrity, optimistic locking (`expectedVersion`), immutability |
| **Architecture Decision Records** | [ADR-002](docs/adr/002-idempotency-and-audit-trail.md) | `Idempotency-Key` SHA-256 deduplication & append-only audit log |
| **Architecture Decision Records** | [ADR-003](docs/adr/003-aws-serverless-readiness.md) | AWS Serverless readiness (API Gateway, Lambda SnapStart, RDS Proxy) |
| **Architecture Decision Records** | [ADR-004](docs/adr/004-modular-monolith-and-integration.md) | Modular monolith vs. microservices, HTTP clients (`RestClient`/Virtual Threads vs. `WebClient`), rate limiting & prod scope |
| **Architecture & AI** | [docs/architecture/AGENTIC_SDLC.md](docs/architecture/AGENTIC_SDLC.md) | Spec-driven AI workflow, deterministic gates, grounded HITL advisory |
| **Architecture & AI** | [docs/architecture/AGENTIC_AWS_ARCHITECTURE.md](docs/architecture/AGENTIC_AWS_ARCHITECTURE.md) | End-to-end Serverless Agentic AI architecture on AWS |
| **Operations & Infra** | [docs/operations/RUNBOOK.md](docs/operations/RUNBOOK.md) | Confluence-ready runbook, swimlane & decision flowcharts, Napkin diagram |
| **Operations & Infra** | [docker/DOCKER_README.md](docker/DOCKER_README.md) | Container build & run guide |
| **Operations & Infra** | [gitops/README.md](gitops/README.md) | GitOps externalized config, Kustomize overlays & ArgoCD sync |

## AWS Serverless Deployment (Optional)
Standard local runs (`.\mvnw.cmd spring-boot:run`), tests (`.\mvnw.cmd test`), and `.\mvnw.cmd package` remain unchanged and continue using embedded Tomcat and in-memory H2.

To build a shaded AWS Lambda deployment JAR (`target/mortgage-pricing-exception-service-0.0.1-SNAPSHOT-lambda.jar`) and deploy via AWS SAM ([template.yaml](template.yaml)):
```powershell
.\mvnw.cmd package -Paws
sam deploy --guided
```
The Lambda function runs with `SPRING_PROFILES_ACTIVE=aws` ([application-aws.yml](src/main/resources/application-aws.yml)), connecting to Amazon RDS PostgreSQL (recommended via RDS Proxy) with Flyway enabled, H2 console disabled, and SnapStart enabled (`PublishedVersions`).

## Production Trade-Offs
- **Header-based Auth (`X-User-Id`)**: Used for local role simulation (`RM`, `REVIEWER`, `INTERNAL`); replace with Spring Security + OIDC/JWT validation in production.
- **In-Memory H2 Database**: Enables zero-setup local runs via Flyway (`V1__init_schema.sql`, `V2__seed_data.sql`); migrate to PostgreSQL in production and add a partial unique index enforcing at most one `APPROVED` request per `application_id`.
- **Idempotency Storage**: `idempotency_records` has no TTL cleanup and relies on transactional read-before-write; production should add key expiration and handle concurrent insert races on the same key.

## Time Spent
- **Core Assignment Scope (~45 mins)**: Specification, Flyway schema/seed data, JPA entities/repositories, core business rules, REST controllers, integration tests, static UI, ADRs `001`–`002`, and `README.md`.
- **Extended Architecture & Polish (~95 mins)**: Dockerization, AWS SAM + SnapStart (`ADR-003`), read-only advisory & talk-back `.ics` copilot, OpenAPI `*Api` interface refactor + Javadoc/comments, GitOps configuration (`gitops/`), Napkin architecture diagram, and Confluence/web runbook.
- **Total (~2 hrs 20 mins)**: See the full module-by-module breakdown in [TIME_ESTIMATE.md](docs/planning/TIME_ESTIMATE.md).
