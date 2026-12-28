# Catalogue d'événements — `cm.josias.payment`

> Les événements `DEMO_*` appartiennent à la tranche de fumée technique temporaire ([ADR 0003](adr/0003-demo-smoke-slice.md)).

## Enveloppe canonique

Utilisée en entrée et en sortie :

```json
{
  "eventId": "<uuid>",
  "eventType": "DEMO_CREATED",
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
| `DEMO_CREATED` | `{ demoId, name, reference, description }` | `POST /demos` |
| `DEMO_UPDATED` | `{ demoId, name, reference, description }` | `PUT /demos/{demoId}` |
| `DEMO_DELETED` | `{ demoId }` | `DELETE /demos/{demoId}` |

## Événements entrants (Inbox JDBC atomique)

- Topic : `${PAYMENT_INBOUND_TOPIC:payment.demo.inbound}`
- Groupe consommateur : `${KAFKA_CONSUMER_GROUP_ID:payment}`
- Source OpenAPI : `cm.josias.payment/specs/openapi/inbound/inbound-events.yaml`
- Factory : `KafkaInboundBeanNames.LISTENER_CONTAINER_FACTORY`
- Idempotence : `INSERT INTO t_inbox_event ... ON CONFLICT (c_id) DO NOTHING` dans `JdbcInboundEventInbox` (doublon ignoré sans second effet).
- Échecs : `recordFailure` en `REQUIRES_NEW` (aucune ligne `PROCESSING` orpheline) ; statut `FAILED` puis `QUARANTINED` après `kapita.kafka.inbound.max-attempts`.
- Messages invalides (JSON illisible, `eventType` inconnu, payload manquant/invalide) : `QUARANTINED` + acquittement immédiat afin de ne pas bloquer la partition.

| `eventType` | Payload | Effet |
|---|---|---|
| `DEMO_SYNC_REQUESTED` | `{ demoId, name, description }` | `SyncDemoUseCase` (upsert dans `t_demo`) |
