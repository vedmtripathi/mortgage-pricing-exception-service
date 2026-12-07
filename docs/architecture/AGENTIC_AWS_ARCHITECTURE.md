# End-to-End Serverless Agentic AI Architecture on AWS

This guide explains how the **Mortgage Pricing Exception Service**—currently running locally with Spring Boot 3, H2, Flyway, and a deterministic read-only advisory endpoint (`GET /api/v1/pricing-exceptions/{id}/advisory`)—can evolve into a full **end-to-end Serverless Agentic AI** system on AWS without sacrificing transactional integrity, role isolation, or human-in-the-loop (HITL) governance.

---

## 1. End-to-End Serverless Agentic Architecture

```mermaid
flowchart TB
    UI["Web UI / Copilot Chat Drawer"] --> APIGW["Amazon API Gateway"]
    APIGW --> CORE["Core Service Lambda (Java 21 + SnapStart)"]
    APIGW --> COPILOT["Agentic Copilot Lambda / Bedrock AgentCore"]

    CORE --> RDSPROXY["Amazon RDS Proxy"]
    RDSPROXY --> RDS[("Amazon RDS PostgreSQL (Source of Record + pgvector)")]

    COPILOT --> BEDROCK["Amazon Bedrock (Nova Pro / Claude + Guardrails)"]
    COPILOT --> MEM[("Amazon DynamoDB (Isolated RM & Reviewer Session Memory)")]
    COPILOT --> MCP["Governed Read-Only MCP Tools"]
    MCP --> CORE
    MCP --> RDS
    MCP --> GRAPH[("Knowledge Graph: Policy Ontology & Margin Metrics")]
```

---

## 2. Core Components & How Each Agentic Pattern Fits

| Layer | AWS / Open Tooling | Role in Mortgage Pricing Exception Service | Governance & Safety Control |
|---|---|---|---|
| **Core Transactional API** | API Gateway + AWS Lambda (Java 21 + SnapStart) + RDS Proxy + RDS PostgreSQL | Runs `PricingExceptionService`, idempotency, `expectedVersion` optimistic locking, and append-only `pricing_exception_history` (already scaffolded in [template.yaml](../../template.yaml) & [ADR-003](../adr/003-aws-serverless-readiness.md)). | ACID source of record; partial unique index `UNIQUE (application_id) WHERE status = 'APPROVED'`. |
| **Interactive Copilot (UI Chat)** | Bedrock Converse API / Bedrock AgentCore + UI Chat Drawer | Lets RMs ask *"What discount band fits APP-1001?"* and Reviewers ask *"Summarize risk and historical precedents for this request."* | **Human-in-the-Loop (HITL)**: Copilot can summarize and draft, never auto-execute `APPROVED` or `DECLINED`. |
| **Isolated Chat Memory** | Amazon DynamoDB (`pricing-copilot-sessions`, PK: `sessionId`, SK: `turnAt`) | Preserves multi-turn context per user session across stateless Lambda invocations. | **Least-Privilege Ownership Boundary**: IAM policy + `userId`/`role` partition guarantees RM sessions cannot read Reviewer sessions. |
| **Policy & Precedent RAG** | Aurora PostgreSQL `pgvector` (or OpenSearch Serverless) + Titan Text Embeddings V2 | Indexes mortgage pricing policy docs, LTV bands, margin floors, and anonymized precedent notes using Hybrid Search + Reciprocal Rank Fusion (RRF). | Grounded citations only—responses must reference retrieved policy clauses and database IDs. |
| **Ontology & Governed Metrics** | Knowledge Graph (Neo4j / Neptune) + Read-Only Query Guard | Maps `CustomerTier -> ProductBundle -> LTVBand -> MaxAllowedDiscountBps` and binds financial metrics to audited SQL queries. | Query Guard rejects write/admin clauses; refuses to answer when no governed metric applies. |
| **Governed MCP Tools** | MCP Server exposing `get_advisory`, `get_history`, `list_requests`, `draft_request` | Standardizes how the agent queries live pricing exception state without direct DB credentials. | Separate read vs. write tool permissions; `POST .../decision` requires explicit Reviewer action and `expectedVersion`. |
| **Input/Output Guardrails** | Amazon Bedrock Guardrails + Audit Trace ID | Filters prompt injection inside free-text `reason` / `decisionComment` fields and redacts customer PII before LLM prompts. | Every copilot suggestion logs a trace reference alongside audit history without mutating request state. |

---

## 3. Why the Current Repository Keeps This Decoupled
- **Assignment & Local-Run Constraint**: The current service runs locally in seconds via `.\mvnw.cmd spring-boot:run` or Docker with zero cloud accounts or paid LLM keys.
- **Upgrade Path Ready**:
  1. [template.yaml](../../template.yaml), [application-aws.yml](../../src/main/resources/application-aws.yml), and [StreamLambdaHandler.java](../../src/main/java/com/mortgage/pricing/lambda/StreamLambdaHandler.java) already prepare the Core Service for API Gateway + Lambda SnapStart + RDS PostgreSQL.
  2. [PricingAdvisoryService.java](../../src/main/java/com/mortgage/pricing/service/PricingAdvisoryService.java) already establishes the **read-only, source-of-record advisory boundary** that an AWS Bedrock / AgentCore copilot would wrap.
