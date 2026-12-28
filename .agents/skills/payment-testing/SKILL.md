---
name: payment-testing
description: Design, run, and inspect unit tests, architectural guards, PostgreSQL Testcontainers dataTest suites, and Cucumber CLI e2eTest suites for cm.josias.payment.
---

# Payment testing

Apply for any behavior change or test request. Detailed rules: `.ai/guidelines.md` **§10** and acceptance matrix in `specs/openapi/documentation.txt` **§14 (A–H)** and **§16**.

## Test layers (3 tiers, zero `ignoreFailures`)

1. **Unit & architectural guards (`./gradlew test`, excludes `data` and `e2e`)**:
   - Pure domain invariants, value objects, and complete allowed/rejected state-transition matrices.
   - Single-responsibility use cases (Mockito BDD + AssertJ): nominal, alternative, rejection, idempotency, repository/audit/history/outbox interactions.
   - Mappers (MapStruct), `ApiExceptionHandler`, `CorrelationIdFilter`, typed inbound event handlers (verify mapping + use-case delegation).
   - Architectural guards: `SoftDeleteQueryCoverageTest` and `TransactionalUseCaseConfigurationTest`.
2. **Data tests (`./gradlew dataTest`, `@Tag("data")`, profile `data`, Testcontainers PostgreSQL 17)**:
   - Liquibase schema migrations from an empty database.
   - EclipseLink 5 JPA mappings, JPQL projections, soft-delete filtering (including native queries), unique constraints (idempotency keys, provider event references, internal references).
   - Outbox: concurrent `SKIP LOCKED` claim, failure recording + backoff retry + recovery-after-failure, dead-letter.
   - Inbox: `ON CONFLICT` deduplication, concurrent consumers, failure incrementing attempts without orphan `PROCESSING` row, quarantine.
   - Keep `spring.kafka.listener.auto-startup=false` and `spring.task.scheduling.enabled=false` in `application-data.yml`; invoke relays directly.
3. **E2E tests (`./gradlew e2eTest`, Cucumber `7.34.3` CLI, profile `e2e`, Testcontainers Postgres 17 + Kafka)**:
   - Tags `@e2e and not @Disabled`, glue `cm.josias.payment.e2e`, features under `src/test/resources/cm/josias/payment/e2e/features/`.
   - Deterministic provider simulation via WireMock or clean test connector adapters behind `PaymentProviderGateway` (never depend on external live sandboxes).
   - Verify HTTP status/body, persisted DB state (explicitly filtering `c_deleted = false` for active entities), `t_payment_status_history`, `t_payment_audit_log`, Kafka domain events (bounded Awaitility polling), and outbox drain.

## Required Payment coverage per feature (§16 + idempotency)

- Nominal + invalid inputs (zero/negative amount, unsupported currency, bad payloads).
- Idempotency: double request, retry after timeout, duplicate callback, duplicate Kafka delivery, replay with mismatched payload.
- Security: unauthenticated (401), invalid JWT (401), insufficient scope (403), cross-application access (404), secret non-exposure, audit immutability.
- Notifications: authenticated, unauthenticated, duplicated, amount/currency mismatch, unknown reference, late `FAILED` on `SUCCEEDED`, recovery after transient error.
- End-to-end scenarios A–H (§14) as features are delivered.

## Isolation & reporting

- Never make scenarios depend on execution order or shared mutable state; seed explicitly via Liquibase `context="e2e"` or isolated per-scenario identifiers.
- Always inspect the actual reports before claiming pass:
  - `build/test-results/test/TEST-*.xml`
  - `build/test-results/dataTest/TEST-*.xml`
  - `build/cucumber-reports/junit/cucumber.xml` and `json/cucumber.json`
- Never set `ignoreFailures = true`. If Docker/JDK/network blocks a check, state the exact blocker and what was actually verified.

## Commands

```bash
cd cm.josias.payment
./gradlew -p ../platform-libs clean build publishToMavenLocal
./gradlew spotlessApply && ./gradlew spotlessCheck
./gradlew test
./gradlew dataTest
./gradlew e2eTest
```
