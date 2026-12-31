# Catalogue d'événements — `cm.josias.payment`

> La tranche temporaire `DEMO_*` a été supprimée en T3 (P01) conformément à [ADR 0003](adr/0003-demo-smoke-slice.md).

## Enveloppe canonique

Utilisée en entrée et en sortie :

```json
{
  "eventId": "<uuid>",
  "eventType": "PaymentCancelled",
  "aggregateId": "<uuid>",
  "occurredAt": "<ISO-8601>",
  "payload": {}
}
```

## Événements sortants (Outbox transactionnel)

- Topic : `${PAYMENT_DOMAIN_EVENTS_TOPIC:payment.domain.events}`
- Clé de partition : `aggregateId` (fallback `eventId`)
- Source OpenAPI : `cm.josias.payment/specs/openapi/outbound/domain-events.yaml`
- Garantie : *at-least-once* via `t_domain_event_outbox`, claim `FOR UPDATE SKIP LOCKED`, backoff exponentiel (`5s * 2^(attempt-1)`, plafonné à `3600s`), dead-letter (`c_dead_lettered_at`) après `payment.outbox.max-attempts`.

| `eventType` | Payload | Déclencheur |
|---|---|---|
| `PaymentSucceeded` | `{ paymentRequestId, transactionId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, paymentMethod, provider, providerReference, providerFeeAmount, confirmedAt }` | `POST /transactions/{transactionId}/verify` confirmé chez le prestataire |
| `PaymentFailed` | `{ paymentRequestId, transactionId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, paymentMethod, provider, providerReference, failureCode, failureReason, failedAt }` | Échec synchrone à l'initialisation ou `POST /transactions/{transactionId}/verify` confirmé `FAILED` |
| `PaymentCancelled` | `{ paymentRequestId, transactionId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, reason, cancelledAt }` | `POST /payment-requests/{requestId}/cancel`, `POST /transactions/{transactionId}/cancel` ou événement entrant `PaymentRequestCancelRequested` |
| `PaymentExpired` | `{ paymentRequestId, transactionId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, reason, expiredAt }` | `POST /admin/payment-requests/expire`, scheduler d'expiration ou auto-expiration à la recréation |
| `PaymentRecorded` | `{ manualPaymentId, applicationId, sourceSystem, externalReference, externalTransferReference, payerReference, amount, currency, paymentMethod, recordedBy, status, potentialDuplicate, receivedAt, recordedAt }` | `POST /manual-payments` |
| `PaymentValidated` | `{ manualPaymentId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, validatedBy, reason, validatedAt }` | `POST /manual-payments/{manualPaymentId}/validate` |
| `PaymentRejected` | `{ manualPaymentId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, rejectedBy, reason, rejectedAt }` | `POST /manual-payments/{manualPaymentId}/reject` |
| `PaymentRecordCorrected` | `{ manualPaymentId, correctionId, applicationId, sourceSystem, externalReference, correctedBy, reason, previousValues, newValues, correctedAt }` | `POST /manual-payments/{manualPaymentId}/correct` |
| `PaymentRecordCancelled` | `{ manualPaymentId, applicationId, sourceSystem, externalReference, payerReference, amount, currency, cancelledBy, reason, cancelledAt }` | `POST /manual-payments/{manualPaymentId}/cancel` |
| `RefundSucceeded` | `{ refundId, originalPaymentType, originalPaymentId, applicationId, executionMode, refundMethod, providerCode, providerRefundId, amount, currency, reason, requestedBy, confirmedAt }` | `POST /refunds/{refundId}/confirm`, `POST /refunds/manual` (`confirmed=true`) ou confirmation directe prestataire |
| `RefundFailed` | `{ refundId, originalPaymentType, originalPaymentId, applicationId, executionMode, refundMethod, providerCode, providerRefundId, amount, currency, reason, requestedBy, failureCode, failureReason, failedAt }` | Échec synchrone `POST /refunds/electronic` ou `POST /refunds/{refundId}/fail` |

## Événements entrants (Inbox JDBC atomique)

- Topic : `${PAYMENT_INBOUND_TOPIC:payment.inbound.events}`
- Groupe consommateur : `${KAFKA_CONSUMER_GROUP_ID:payment}`
- Source OpenAPI : `cm.josias.payment/specs/openapi/inbound/inbound-events.yaml`
- Factory : `KafkaInboundBeanNames.LISTENER_CONTAINER_FACTORY`
- Idempotence : `INSERT INTO t_inbox_event ... ON CONFLICT (c_id) DO NOTHING` dans `JdbcInboundEventInbox` (doublon ignoré sans second effet).
- Échecs : `recordFailure` en `REQUIRES_NEW` (aucune ligne `PROCESSING` orpheline) ; statut `FAILED` puis `QUARANTINED` après `kapita.kafka.inbound.max-attempts`.
- Messages invalides (JSON illisible, `eventType` inconnu, payload manquant/invalide) : `QUARANTINED` + acquittement immédiat afin de ne pas bloquer la partition.

| `eventType` | Payload | Effet |
|---|---|---|
| `PaymentRequestCancelRequested` | `{ applicationId, paymentRequestId, requestedBy, reason }` | `CancelPaymentRequestFromEventUseCase` (transition idempotente `OPEN -> CANCELLED` + `PaymentCancelled`) |
