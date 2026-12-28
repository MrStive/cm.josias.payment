---
name: payment-review
description: Final mandatory review checklist for every change in cm.josias.payment against Payment domain rules, architecture, Liquibase, security, performance, and testing skills.
---

# Payment change review

Use this skill as the required final step after every change and before reporting completion.

## Review workflow

1. Inspect the complete diff (`git status`, `git diff`) and surrounding contracts/config — not only isolated lines.
2. Check every applicable skill: `payment-architecture`, `payment-domain`, `payment-liquibase`, `payment-security-performance`, `payment-testing`.
3. Look specifically for concrete defects and skill violations:
   - **Layer & contract violations**: Spring/JPA/Kafka/Jackson imports in `domain`/`application`, business logic in controllers/handlers/mappers/entities, edits to `build/generated/**` or `bin/`, missing OpenAPI-first update.
   - **Payment domain violations**: client business concepts leaked into Payment, opaque references interpreted/transformed, card data stored, confirmation on init response/timeout/unauthenticated callback, `SUCCEEDED -> FAILED` transition, refund exceeding cumulative initial amount, silent deletion of manual payment/history/audit.
   - **Persistence & transaction defects**: `save(toJpa(domain))` in updates, remote provider HTTP call inside a DB transaction, missing `c_deleted = false` in native SQL, EclipseLink JPQL pitfalls (`nativeQuery` projections, `CASE` boolean columns, reserved alias `type`), non-forward-only Liquibase edits, `valueDate` with trailing `Z`, wrong fixture context.
   - **Security & multi-app defects**: `applicationId` read from request body instead of JWT, missing `applicationId` predicate in DB queries, missing scope matcher or breached `denyAll()`, unauthenticated webhook path, secret/token/PII leaked in DB/logs/errors, missing idempotency key/hash/unique constraint, missing `PaymentAuditLog` or `PaymentStatusHistory`.
   - **Stack hygiene**: Hibernate ORM (`hibernate-core` / `spring-boot-hibernate`), Spring Boot `3.4.*`, `kapita-kafka-outbox-starter`, `io.spring.dependency-management`, or `com.fasterxml.jackson.databind` in `src/` or `platform-libs/`.
   - **Testing gaps**: missing unit/data/e2e coverage for the changed layer, `ignoreFailures = true`, uninspected XML/JSON reports, or unverified claims.
4. Fix actionable issues found, re-run affected checks, and inspect the resulting diff and reports. Do not silently waive findings.
5. Report concisely: outcome, fixed findings, unresolved findings + impact, exact verification commands run with report inspection status, and any §17 decisions still pending.

## Commands

```bash
cd cm.josias.payment
./gradlew spotlessCheck
./gradlew dependencies --configuration runtimeClasspath
```
