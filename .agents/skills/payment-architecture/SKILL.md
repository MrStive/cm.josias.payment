---
name: payment-architecture
description: Implement or review production changes in cm.josias.payment while preserving its hexagonal architecture, OpenAPI-first boundaries, two-phase provider transactions, EclipseLink persistence conventions, and outbox/inbox event flows.
---

# Payment architecture

Apply this skill to production code, API, persistence, messaging, provider connector, or dependency changes. Detailed rules live in `.ai/guidelines.md` **§1, §3, §4, §5, §6, §7, §9**.

## Boundaries

- Keep business rules and state machines in `domain`; keep single-responsibility orchestration in `application/usecase`.
- Declare outbound ports in `application/outbound` (and provider ports in `application/outbound/provider`). Implement them in `adapter/persistence/jpa/outbound`, `adapter/outbound/messaging`, or `adapter/outbound/provider/<provider>`.
- Keep HTTP controllers, `CorrelationIdFilter`, transport mapping, and `ApiExceptionHandler` in `adapter/rest/inbound`.
- Do not let `domain` or `application` depend on Spring, JPA, Kafka, Jackson, or generated OpenAPI DTOs. Map strictly at adapter boundaries.
- Keep wiring and `@ConfigurationProperties` in `config` (`SpringBeans`, `SecurityConfig`, `Scopes`, `TransactionalUseCaseConfiguration`). Annotate the Spring-wired constructor with `@Autowired` whenever a bean exposes a secondary constructor for tests.
- Return application views/projections for read use cases; never expose JPA entities or generated DTOs inward.

## API, persistence, and EclipseLink rules

- Edit `specs/openapi/inbound/{main,inbound-events}.yaml` and `specs/openapi/outbound/domain-events.yaml` first; never hand-edit `build/generated/**` or `bin/`.
- Keep REST, domain, persistence, and event mappings distinct (MapStruct).
- For every JPA `update`, load the existing managed entity by id, mutate only updateable fields, and save that instance. Never call `save(toJpa(domain))` for updates.
- JPQL / EclipseLink 5 rules: use JPQL (not `nativeQuery = true`) for interface/Tuple projections; project scalar counts instead of `CASE ... AS flag` booleans; never alias a projection with reserved keyword `type`; write explicit `ORDER BY` in JPQL and pass an unsorted `PageRequest` for multi-alias queries; bound every list with `PageSpec` (max `100`).
- Preserve soft-delete filtering (`SoftDeleteJpaEntity` + `SoftDeleteQueryCoverageTest`) on every entity and native query (except ADR-justified append-only audit/history tables).

## Transactions, events, and provider connectors

- Annotate state-changing use cases with `@TransactionalUseCase`.
- **Never hold a database transaction open across remote HTTP calls** to payment providers: use Phase 1 (short TX: idempotency + persist `INITIATED`/`PENDING`) → remote call outside TX (timeout, bounded retries, circuit breaker) → Phase 2 (short TX: normalized outcome, `PaymentStatusHistory`, `PaymentAuditLog`, outbox event).
- Outbound events: persist to `t_domain_event_outbox` in the same TX as the aggregate update; never inject `KafkaTemplate` into use cases or controllers.
- Kafka inbound flow: `@KafkaListener` → `JdbcInboundEventInbox` deduplication → typed `InboundEventHandler` → MapStruct mapper → use case → domain → outbound port.
- Provider webhooks flow: webhook controller → raw persistence in `t_payment_notification` → connector signature/auth verification → deduplication → use case → state transition + history + audit + outbox.
- Add new providers exclusively as independent adapters under `adapter/outbound/provider/<provider>` behind common ports without modifying the core domain.

## Change workflow

1. Trace the path from OpenAPI contract through controller/handler, use case, port, and adapter/domain.
2. Keep each change in its owning layer; never leak responsibilities across layers to simplify a test.
3. Update contract, mapping, Liquibase migration, event schema, and tests together.
4. Read `payment-domain`, `payment-liquibase`, `payment-security-performance`, and `payment-testing` as applicable.

## Commands

```bash
cd cm.josias.payment && ./gradlew mainOpenApiGenerate domainEventsOpenApiGenerate inboundEventsOpenApiGenerate compileJava
```
