# Payment project instructions

Before changing this project, read the applicable skill(s) under [`../.agents/skills/`](../.agents/skills/) together with [`../.ai/guidelines.md`](../.ai/guidelines.md) and [`specs/openapi/documentation.txt`](specs/openapi/documentation.txt):

- `payment-review` for every task that changes or reviews this project; use it for the final review against all applicable project skills.
- `payment-architecture` for production code, API, persistence, messaging, provider connector, or dependency changes.
- `payment-domain` for Payment rules (P01–P09), state machines, invariants, use cases, and §17 decisions.
- `payment-liquibase` for schema, seed data, indexes, constraints, or database test changes.
- `payment-testing` for any behavior change or test work.
- `payment-security-performance` for authentication, authorization, multi-application isolation, webhooks, secrets, idempotency, audit, query/runtime performance, or resilience changes.

Apply these project rules together with the existing implementation. If the source code and a skill disagree, identify the mismatch and prefer confirmed current behavior; update the skill only when a durable project convention has changed. The temporary `Demo` smoke slice has been removed in T3 (P01) per `../docs/adr/0003-demo-smoke-slice.md`.

## Mandatory domain-agnostic & multi-application rule

Payment is a **generic, independent, multi-application payment infrastructure**. It processes money and payment operations only; client applications remain responsible for business meaning. Never introduce client business concepts (profiles, business roles, customers, products, orders, invoices, subscriptions, leases, contracts, debts, commercial balances, tariffs). Treat `externalReference`, `payerReference`, `recordedBy`, `requestedBy`, `sourceSystem`, and `description` as opaque references. Always derive `applicationId` from the authenticated JWT security context (never from a request body) and enforce isolation on every read and write.

## Mandatory inbound event and provider webhook flows

- **Kafka inbound events**: `transport (@KafkaListener) -> JdbcInboundEventInbox deduplication -> typed InboundEventHandler -> MapStruct mapper -> @TransactionalUseCase -> domain -> outbound port -> JPA/JDBC`.
- **Provider webhooks / callbacks (P06)**: `webhook controller -> raw persistence in t_payment_notification BEFORE business processing -> provider signature/auth verification via connector port -> deduplication -> @TransactionalUseCase -> domain state transition + status history + audit log + transactional outbox`.

Handlers and webhook controllers must not contain business rules, must not directly mutate JPA entities, and must not stop at logging when state must change. An unauthenticated notification must never confirm a transaction.

## Mandatory JPA update and transaction hygiene

For JPA updates, follow `JpaPaymentRequestRepository` / `JpaPaymentProviderRepository`: load the existing managed entity by identifier, mutate only the updateable fields on that managed instance, then save it. Do not implement updates as `save(toJpa(domain))`, which replaces the entity with a detached instance and can break optimistic-lock/version semantics.

Never hold a database transaction open across remote HTTP calls to external payment providers. Use the two-phase transaction pattern documented in `../.ai/guidelines.md` §4.

## Packages and OpenAPI

- Root package: `cm.josias.payment` (`build/generated` under `cm.josias.generated.payment.*` — never edit generated code).
- Specs: `specs/openapi/inbound/{main,inbound-events}.yaml`, `specs/openapi/outbound/domain-events.yaml`.
- Tests: `test` (unit + architectural guards, excludes `data` and `e2e`), `dataTest` (`@Tag("data")`, PostgreSQL 17 Testcontainers, no `ignoreFailures`), `e2eTest` (Cucumber CLI, Postgres 17 + Kafka).
