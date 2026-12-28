---
name: payment-liquibase
description: Evolve the cm.josias.payment PostgreSQL database with forward-only Liquibase 5 XML changelogs, strict constraints/indexes, soft-delete and append-only separation, and Testcontainers verification.
---

# Liquibase and database changes

Apply for schema, index, constraint, Liquibase seed data, or persistence integration-test changes. Detailed rules: `.ai/guidelines.md` **§5**.

## Changelog rules

- Master changelog: `src/main/resources/cm/josias/payment/adapter/persistence/liquibase/changelog/master.xml`, including `internal/v-N.xml` files.
- Use `PAYMENT-<ticket>:<sequence>` changeset IDs (e.g., `PAYMENT-3:1`).
- **Forward-only**: never rewrite or delete an already-applied changeset. Always add a new `internal/v-N.xml` migration and include it in `master.xml`.
- Never rely on ORM DDL generation (`eclipselink.ddl-generation=none`). Keep JPA mappings strictly aligned with migrated tables/columns.

## PostgreSQL 17 schema & naming conventions

- Tables `t_*`, columns `c_*`.
- Mutable domain tables include `c_deleted` (boolean, not null, default `false`) and `c_version` (`int8`, not null, default `0`).
- Immutable append-only tables (`t_payment_audit_log`, `t_payment_status_history`) must **not** be soft-deleted; document them via ADR and explicitly allowlist them if mapped through JPA (`SoftDeleteQueryCoverageTest`).
- Enforce critical invariants at the database layer as last line of defense:
  - Unique `(c_application_id, c_operation, c_idempotency_key)` on `t_idempotency_key`.
  - Unique provider event reference on `t_payment_notification` (where provided by the provider).
  - Unique internal transaction reference on `t_payment_transaction`.
  - Appropriate indexes for `applicationId` isolation queries, `PENDING` verification scans, outbox claims (`c_next_retry_at`, `c_created_at`), and failed inbox events.
- Use exact decimal/numeric or integer minor-unit types for monetary amounts (`numeric(19, 4)` or confirmed ADR type) — never `float`/`double`.

## Seed data & contexts

- Keep production schema migrations separate from test fixtures. Tag fixtures with `context="e2e"` (never loaded in production or default `data` profile).
- **Critical PostgreSQL/Liquibase pitfall**: never write a `valueDate` timestamp with a trailing `Z` (e.g. `2026-12-23T10:30:00Z`), because Liquibase renders it as unquoted SQL and PostgreSQL rejects it. Always use `2026-12-23T10:30:00`.
- Verify schema creation from an empty database and PostgreSQL-specific constraints/queries (`ON CONFLICT`, `FOR UPDATE SKIP LOCKED`, partial indexes, soft-delete) via `@Tag("data")` tests (`./gradlew dataTest`, **no** `ignoreFailures = true`). H2 is never a substitute.

## Commands

```bash
cd cm.josias.payment && ./gradlew dataTest
```
