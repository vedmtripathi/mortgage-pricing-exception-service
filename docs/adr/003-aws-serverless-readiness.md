# ADR-003: AWS Serverless Readiness (API Gateway, Lambda SnapStart, and RDS PostgreSQL)

- **Status**: Accepted
- **Date**: 2026-12-06

## Context
The Mortgage Pricing Exception Service runs locally and in Docker as a self-contained Spring Boot 3 application backed by an in-memory H2 database (`jdbc:h2:mem:pricingdb`) and Flyway migrations (`V1__init_schema.sql`, `V2__seed_data.sql`). While ideal for local development, automated testing, and single-container demos, we also want a non-breaking path to deploy the exact same domain logic, REST API, Flyway migrations, and static UI on AWS Serverless (Amazon API Gateway + AWS Lambda) without altering local developer workflows.

Running a Spring Boot service on AWS Lambda introduces three architectural constraints:
1. **Ephemeral, horizontally scaled compute**: Lambda execution environments are stateless and scale independently per concurrent request. An in-memory H2 database cannot share state across Lambda instances and loses all data when an execution environment recycles.
2. **Database connection limits**: Bursting Lambda concurrency can quickly exhaust PostgreSQL `max_connections` if each execution environment opens direct connections.
3. **JVM & Spring Boot cold starts**: Bootstrapping the JVM, Spring `ApplicationContext`, Hibernate/JPA metamodel, and Flyway on a fresh Lambda container can take several seconds without cold-start mitigation.

## Decision
1. **Dual-Runtime Packaging via Maven `aws` Profile (`pom.xml`)**:
   - Keep `spring-boot-starter-web` (with embedded Tomcat) and `com.h2database:h2` intact for default builds (`./mvnw package`, `./mvnw spring-boot:run`, `./mvnw test`, and Docker).
   - Add `com.amazonaws.serverless:aws-serverless-java-container-springboot3`, `org.postgresql:postgresql` (`runtime`), and `org.flywaydb:flyway-database-postgresql` (`runtime`).
   - Add an opt-in Maven `aws` profile (`./mvnw package -Paws`) that skips `spring-boot-maven-plugin` repackaging and uses `maven-shade-plugin` (excluding `org.apache.tomcat.embed:*`) to produce `target/mortgage-pricing-exception-service-0.0.1-SNAPSHOT-lambda.jar`.
2. **Lambda Entry Point (`StreamLambdaHandler`)**:
   - Add `com.mortgage.pricing.lambda.StreamLambdaHandler` implementing AWS Lambda's `RequestStreamHandler`.
   - It delegates incoming API Gateway HTTP API (v2) and REST API (v1) proxy events into `PricingExceptionApplication` via `SpringBootLambdaContainerHandler` without modifying any controllers or services.
3. **Externalized PostgreSQL + RDS Proxy Configuration (`application-aws.yml`)**:
   - Activate the `aws` Spring profile (`SPRING_PROFILES_ACTIVE=aws`) in AWS Lambda (`template.yaml`).
   - Replace in-memory H2 with Amazon RDS PostgreSQL via `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`, with `spring.h2.console.enabled: false` and `spring.flyway.enabled: true`.
   - Use **Amazon RDS Proxy** in front of RDS PostgreSQL and configure HikariCP conservatively (`maximum-pool-size: 5`, `minimum-idle: 0`) so concurrent Lambda instances share pooled database connections safely and avoid stale TCP sockets after snapshot restore.
   - Note: Because `PricingExceptionRequest` relies on `@Version` (`lock_version`) and transactional invariants (ADR-001, ADR-002), a shared ACID-compliant PostgreSQL database preserves optimistic locking, idempotency uniqueness, and append-only audit history across all Lambda instances.
4. **Cold-Start Mitigation via AWS Lambda SnapStart (`template.yaml`)**:
   - Configure `Runtime: java21` with `SnapStart: ApplyOn: PublishedVersions` and `AutoPublishAlias: live` on the SAM `AWS::Serverless::Function`.
   - `StreamLambdaHandler` initializes `SpringBootLambdaContainerHandler` during Lambda `INIT` (before snapshot creation), so SnapStart captures the initialized JVM and Spring `ApplicationContext` and resumes new execution environments from the encrypted memory/disk snapshot in sub-second latency.

## Consequences
- **Positive**:
  - Zero disruption to local runs (`./mvnw spring-boot:run`), Docker builds, or the `@SpringBootTest` + `MockMvc` suite (`./mvnw test`).
  - Identical business logic, `ProblemDetail` error handling, OpenAPI schema, and Flyway SQL migrations run in both local/Docker and AWS Lambda environments.
  - SnapStart eliminates multi-second Spring Boot cold starts on Java 21, while RDS Proxy prevents connection exhaustion under Lambda burst scaling.
- **Trade-offs & Production Hardening**:
  - Lambda functions connecting to RDS / RDS Proxy must be placed in private VPC subnets with appropriate security groups and Secrets Manager / SSM integration for `SPRING_DATASOURCE_PASSWORD` (the SAM `template.yaml` provides parameter placeholders for these values).
  - With SnapStart enabled, avoid keeping pre-opened JDBC connections in the snapshot (`minimum-idle: 0` helps, and CRaC hooks can be added if warm-up priming is introduced later).
  - As noted in ADR-001, a PostgreSQL-specific migration adding a partial unique index (`UNIQUE (application_id) WHERE status = 'APPROVED'`) should be added when targeting multi-node/concurrent PostgreSQL production workloads.
