# Architecture — `cm.josias.payment`

Architecture hexagonale / DDD stricte sur Spring Boot **4.1.0**, Java **25**, Gradle **9.5.1**.

## Flux principaux

```mermaid
flowchart LR
  REST["REST (OpenAPI *Api)"] --> CTRL["DemoController + RestMapper"]
  KAFKA_IN["Kafka inbound"] --> CONS["DemoInboundEventConsumer"]
  CONS --> KIC["KafkaInboundConsumer + JdbcInboundEventInbox"]
  KIC --> HDLR["DemoSyncRequestedEventHandler"]
  CTRL --> UC["Use Cases (@TransactionalUseCase)"]
  HDLR --> UC
  UC --> DOM["Domain (pur Java + JSpecify)"]
  UC --> REPO_PORT["DemoRepository (port)"]
  UC --> PUB_PORT["DomainEventPublisher (port)"]
  REPO_PORT --> JPA["JpaDemoRepository (EclipseLink 5)"]
  JPA --> PG[(PostgreSQL 17)]
  PUB_PORT --> OUTBOX["JdbcDomainEventOutbox"]
  OUTBOX --> PG
  RELAY["DomainEventOutboxRelay"] --> PG
  RELAY --> KAFKA_OUT["Kafka outbound"]
```

## Découpage des couches

- `cm.josias.payment.domain` : agrégats, value objects, événements domaine, exceptions (`PAYMENT-<http>-<seq>`). Zéro dépendance framework.
- `cm.josias.payment.application` : ports sortants, use cases simples câblés dans `config/SpringBeans`, projections (`views/`). Zéro annotation Spring/JPA/Kafka.
- `cm.josias.payment.adapter.rest.inbound` : implémentations d'interfaces OpenAPI, `RestMapper`, `ApiExceptionHandler`, `ApiError`.
- `cm.josias.payment.adapter.persistence.jpa.outbound` : entités `SoftDeleteJpaEntity`, repositories Spring Data confinés, `JpaMapper`, `DemoJpaConfiguration`.
- `cm.josias.payment.adapter.inbound.messaging` : consommateurs `@KafkaListener` (factory kapita), `InboundEventHandler<T>`, mappers entrants.
- `cm.josias.payment.adapter.outbound.messaging` : `OutboxDomainEventPublisher`, `DomainEventContractMapper`, `JdbcDomainEventOutbox`, `DomainEventOutboxStore`, `DomainEventOutboxRelay`.
- `cm.josias.payment.config` : `SecurityConfig`, `Scopes`, `SpringBeans`, `TransactionalUseCaseConfiguration`, `PaymentProperties`.

Voir `.ai/guidelines.md` pour l'ensemble des règles et anti-patterns.
