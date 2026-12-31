# Architecture — `cm.josias.payment`

Architecture hexagonale / DDD stricte sur Spring Boot **4.1.0**, Java **25**, Gradle **9.5.1**, intégrant **Flutterwave API v3** derrière des ports prestataires génériques ([ADR 0005](adr/0005-flutterwave-v3-provider-integration.md)).

## Flux principaux

```mermaid
flowchart LR
  REST["REST (OpenAPI *Api)"] --> FILTER["CorrelationIdFilter"]
  FILTER --> CTRL["Controllers + RestMapper"]
  KAFKA_IN["Kafka inbound"] --> CONS["Inbound Consumer"]
  CONS --> KIC["KafkaInboundConsumer + JdbcInboundEventInbox"]
  KIC --> HDLR["InboundEventHandler"]
  CTRL --> UC["Use Cases (@TransactionalUseCase)"]
  HDLR --> UC
  UC --> CTX["ClientApplicationContext (JWT)"]
  UC --> IDEM["IdempotencyStore (t_idempotency_key)"]
  UC --> DOM["Domain (pur Java + JSpecify)"]
  UC --> AUD["PaymentAuditLogger (append-only)"]
  UC --> HIST["PaymentStatusHistoryRepository (append-only)"]
  UC --> REPO["Repositories (EclipseLink 5 / JDBC)"]
  UC --> PUB["OutboxDomainEventPublisher"]
  REPO --> PG[(PostgreSQL 17)]
  IDEM --> PG
  AUD --> PG
  HIST --> PG
  PUB --> PG
  RELAY["DomainEventOutboxRelay"] --> PG
  RELAY --> KAFKA_OUT["Kafka outbound"]
```

## Découpage des couches

- `cm.josias.payment.domain` : agrégats, value objects (`ApplicationId`, `Money`, `CurrencyCode`, `SupportedCurrencies`, `OpaqueReference`, `IdempotencyKey`), `audit/`, `history/`, `provider/` (`PaymentProvider`, `ProviderCode`, `ProviderType`, `ProviderEnvironment`, `ProviderAuthMechanism`), `request/` (`PaymentRequest`, `PaymentRequestId`, `PaymentRequestStatus`, `PaymentCancelledEvent`, `PaymentExpiredEvent`), `transaction/` (`PaymentTransaction`, `PaymentTransactionId`, `TransactionStatus`, `PaymentSucceededEvent`, `PaymentFailedEvent`), `notification/` (`PaymentNotification`, `PaymentNotificationId`, `NotificationStatus`), `manual/` (`ManualPayment`, `ManualPaymentId`, `ManualPaymentStatus`, `ManualPaymentCorrection`, `PaymentEvidence`, événements P05), `refund/` (`Refund`, `RefundId`, `RefundStatus`, `RefundExecutionMode`, `RefundSucceededEvent`, `RefundFailedEvent`), `reconciliation/` (`ReconciliationAnomaly`, `AnomalyType`, `AnomalyResolutionStatus`, `ReconciliationSource`), événements domaine, exceptions (`PAYMENT-<http>-<seq>`). Zéro dépendance framework.
- `cm.josias.payment.application` : ports sortants (`ClientApplicationContext`, `IdempotencyStore`, `PaymentAuditLogger`, `PaymentAuditQueryRepository`, `PaymentStatusHistoryRepository`, `PaymentProviderRepository`, `PaymentRequestRepository`, `PaymentTransactionRepository`, `PaymentNotificationRepository`, `ManualPaymentRepository`, `ManualPaymentCorrectionRepository`, `PaymentEvidenceRepository`, `RefundRepository`, `ReconciliationAnomalyRepository`, `TransactionRunner`, etc.), ports connecteurs prestataires (`application/outbound/provider/{PaymentProviderGateway,PaymentProviderGatewayRegistry,ProviderSecretResolver}` + DTOs normalisés), use cases simples câblés dans `config/SpringBeans` (transactions courtes en plusieurs phases via `TransactionRunner` pour `InitiateElectronicPaymentUseCase`, `VerifyTransactionStatusUseCase`, `ReceiveProviderWebhookUseCase`, `ReplayPaymentNotificationUseCase`, `InitiateElectronicRefundUseCase`, `ReconcileProviderTransactionsUseCase` et `VerifyPendingTransactionsBatchUseCase`), `usecase/support/{RequestPayloadHasher,IdempotentOperationExecutor,IsoTimestampParser}`, projections (`views/`). Zéro annotation Spring/JPA/Kafka.
- `cm.josias.payment.adapter.rest.inbound` : implémentations d'interfaces OpenAPI (`AuditController`, `ProviderController`, `PaymentMethodController`, `PaymentRequestController`, `TransactionController`, `WebhookController`, `NotificationController`, `ManualPaymentController`, `RefundController`, `ReconciliationController`), `CorrelationIdFilter`, `RestMapper`, `ApiExceptionHandler`, `ApiError`.
- `cm.josias.payment.adapter.observability` : `PaymentOperationalMetrics` (gauges Micrometer cachées pour les transactions en attente/incertaines/échouées, outbox/DLQ, quarantaine inbox/notifications, anomalies de rapprochement et disponibilité des prestataires via circuit breaker ; `/actuator/metrics/**` sécurisé par `payment:admin:observability:read`).
- `cm.josias.payment.adapter.inbound.scheduling` : `PaymentRequestExpirationScheduler` (désactivable via `payment.requests.expiration-sweep-enabled`).
- `cm.josias.payment.adapter.security` : `JwtClientApplicationContext` (extraction de `applicationId` depuis les claims JWT configurés).
- `cm.josias.payment.adapter.persistence.jdbc.outbound` : `JdbcIdempotencyStore`, `JdbcPaymentAuditRepository` (append-only), `JdbcPaymentStatusHistoryRepository` (append-only), `JdbcPaymentNotificationRepository` (persistance brute des webhooks avant authentification, déduplication partielle `uk_payment_notif_provider_event`), `JdbcManualPaymentCorrectionRepository` (append-only), `JdbcPaymentEvidenceRepository` (append-only), `JdbcReconciliationAnomalyRepository`.
- `cm.josias.payment.adapter.persistence.jpa.outbound` : entités `SoftDeleteJpaEntity` (`PaymentProviderJpa`, `PaymentRequestJpa`, `PaymentTransactionJpa`, `ManualPaymentJpa`, `RefundJpa`), repositories Spring Data confinés, `JpaMapper`, `PaymentJpaConfiguration`.
- `cm.josias.payment.adapter.inbound.messaging` : `PaymentInboundEventConsumer` (`@KafkaListener`, factory kapita), `PaymentRequestCancelRequestedEventHandler`, `PaymentInboundEventMapper`.
- `cm.josias.payment.adapter.outbound.messaging` : `OutboxDomainEventPublisher`, `DomainEventContractMapper`, `JdbcDomainEventOutbox`, `DomainEventOutboxStore`, `DomainEventOutboxRelay`.
- `cm.josias.payment.adapter.outbound.provider` : `EnvironmentProviderSecretResolver`, `DefaultPaymentProviderGatewayRegistry` (état circuit breaker Resilience4j), `simulated/SimulatedProviderGateway`, et `flutterwave/FlutterwaveProviderAdapter` (connecteur Flutterwave API v3 : `mobile_money_franco`, `/v3/payments`, `verify` / `verify_by_reference`, circuit breaker + retry sur `GET` uniquement, validation `verif-hash` en temps constant, sanitisation des secrets, contrat [flutterwave-v3.yaml](../cm.josias.payment/specs/openapi/outbound/flutterwave-v3.yaml)).
- `cm.josias.payment.config` : `SecurityConfig`, `Scopes`, `SpringBeans`, `TransactionalUseCaseConfiguration`, `PaymentProperties`.

Voir `.ai/guidelines.md` pour l'ensemble des règles et anti-patterns.
