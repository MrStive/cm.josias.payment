# Runbook — `cm.josias.payment`

## Démarrage local

1. Publier `platform-libs` en local :
   ```bash
   cd cm.josias.payment
   ./gradlew -p ../platform-libs clean build publishToMavenLocal
   ```
2. Démarrer PostgreSQL 17 et Kafka (ou pointer `DB_*` et `KAFKA_BOOTSTRAP_SERVERS`).
3. Lancer le service :
   ```bash
   ./gradlew bootRun --args='--spring.profiles.active=local'
   ```
4. Vérifier la santé : `curl -i http://localhost:8080/actuator/health` → `200 OK` (`{"status":"UP"}`).

## Opérations Inbox (`t_inbox_event`)

- Lister les messages en quarantaine :
  ```sql
  SELECT c_id, c_type, c_attempts, c_last_error, c_created_at
  FROM t_inbox_event
  WHERE c_status = 'QUARANTINED'
  ORDER BY c_created_at DESC
  LIMIT 50;
  ```
- Inspecter les échecs retryables : filtrer sur `c_status = 'FAILED'`.

## Opérations Outbox (`t_domain_event_outbox`)

- Lister les messages en dead-letter :
  ```sql
  SELECT c_id, c_event_type, c_aggregate_id, c_attempts, c_last_error, c_dead_lettered_at
  FROM t_domain_event_outbox
  WHERE c_dead_lettered_at IS NOT NULL
  ORDER BY c_dead_lettered_at, c_id
  LIMIT 50;
  ```
- Rejouer après correction de la cause racine : remettre `c_dead_lettered_at = NULL`, `c_attempts = 0`, `c_next_retry_at = CURRENT_TIMESTAMP`, `c_claimed_until = NULL`.

## Opérations Idempotence & Audit (P09)

- Inspecter les clés d'idempotence bloquées en `IN_PROGRESS` :
  ```sql
  SELECT c_id, c_application_id, c_operation, c_idempotency_key, c_created_at, c_expires_at
  FROM t_idempotency_key
  WHERE c_status = 'IN_PROGRESS'
  ORDER BY c_created_at ASC
  LIMIT 50;
  ```
- Consulter les dernières traces d'audit (lecture seule, table append-only) :
  ```sql
  SELECT c_id, c_application_id, c_entity_type, c_entity_id, c_action, c_actor_type, c_occurred_at
  FROM t_payment_audit_log
  ORDER BY c_occurred_at DESC
  LIMIT 50;
  ```

## Opérations Rapprochement & Anomalies (`t_reconciliation_anomaly`, P08)

- Déclencher une vérification par lot des transactions `PENDING` (scope `payment:admin:reconciliation:write`) : `POST /admin/reconciliation/verify-pending?limit=50`.
- Lancer un rapprochement global via API prestataire : `POST /admin/reconciliation/run` (`{ "providerCode": "FLUTTERWAVE", "from": "2026-12-01", "to": "2026-12-31", "currency": "XAF" }`).
- Importer un extrait normalisé JSON ou CSV : `POST /admin/reconciliation/import`.
- Consulter les anomalies ouvertes (`GET /admin/reconciliation/anomalies?resolutionStatus=OPEN`) et les traiter (`POST /admin/reconciliation/anomalies/{anomalyId}/resolve` avec `IN_REVIEW`, `RESOLVED` ou `DISMISSED`). Aucune anomalie ne modifie automatiquement une transaction financière.

## Opérations Remboursements (`t_refund`, P07)

- Lister les remboursements `PENDING` ou incertains à suivre/confirmer (`POST /refunds/{refundId}/confirm` ou `/fail`) :
  ```sql
  SELECT c_id, c_application_id, c_original_payment_type, c_original_payment_id, c_execution_mode, c_amount, c_currency, c_status, c_uncertain, c_requested_at
  FROM t_refund
  WHERE c_deleted = false
    AND c_status IN ('INITIATED', 'PENDING')
  ORDER BY c_uncertain DESC, c_requested_at ASC
  LIMIT 50;
  ```

## Opérations Paiements manuels (`t_manual_payment`, P05)

- Inspecter les paiements manuels signalés comme doublons potentiels ou en attente de validation :
  ```sql
  SELECT c_id, c_application_id, c_external_reference, c_payment_method, c_amount, c_currency, c_status, c_potential_duplicate, c_duplicate_warning, c_recorded_at
  FROM t_manual_payment
  WHERE c_deleted = false
    AND (c_potential_duplicate = true OR c_status = 'PENDING_VALIDATION')
  ORDER BY c_recorded_at DESC
  LIMIT 50;
  ```
- Consulter l'historique immuable des corrections (`t_manual_payment_correction`) :
  ```sql
  SELECT c_id, c_manual_payment_id, c_corrected_by, c_reason, c_previous_values, c_new_values, c_corrected_at
  FROM t_manual_payment_correction
  ORDER BY c_corrected_at DESC
  LIMIT 50;
  ```

## Opérations Notifications / Webhooks (`t_payment_notification`, P06)

- **Chaîne de sécurité dédiée** : `POST /webhooks/{providerCode}` (ex. `/webhooks/flutterwave`) n'accepte pas de JWT client ; l'authenticité repose exclusivement sur la signature / secret hash du prestataire (`verif-hash` en temps constant pour Flutterwave). Les en-têtes secrets ne sont **jamais** stockés en base ni journalisés.
- **Consultation admin** (scope `payment:admin:notification:read`) :
  - `GET /admin/notifications?status=QUARANTINED`
  - `GET /admin/notifications?status=FAILED`
  - `GET /admin/notifications/{notificationId}`
- **Reprise admin** (scope `payment:admin:notification:write`) :
  - `POST /admin/notifications/{notificationId}/replay` (autorisé uniquement pour les notifications **authentifiées** en statut `QUARANTINED` ou `FAILED` ; déclenche systématiquement une vérification serveur `/verify` hors transaction DB).
- Inspecter les anomalies récentes en base :
  ```sql
  SELECT c_id, c_provider_code, c_provider_event_id, c_transaction_id, c_status, c_attempts, c_failure_reason, c_received_at
  FROM t_payment_notification
  WHERE c_status IN ('QUARANTINED', 'FAILED', 'REJECTED_UNAUTHENTICATED')
  ORDER BY c_received_at DESC
  LIMIT 50;
  ```

## Opérations Transactions électroniques (`t_payment_transaction`, P02/P04)

- Lister les transactions `PENDING` incertaines (à vérifier via `POST /transactions/{transactionId}/verify`) :
  ```sql
  SELECT c_id, c_application_id, c_internal_reference, c_provider_code, c_uncertain, c_expires_at
  FROM t_payment_transaction
  WHERE c_deleted = false
    AND c_status = 'PENDING'
  ORDER BY c_uncertain DESC, c_expires_at ASC
  LIMIT 50;
  ```

## Opérations Demandes de paiement (`t_payment_request`, P01)

- Lister les demandes `OPEN` échues en attente d'expiration :
  ```sql
  SELECT c_id, c_application_id, c_external_reference, c_amount, c_currency, c_expires_at
  FROM t_payment_request
  WHERE c_deleted = false
    AND c_status = 'OPEN'
    AND c_expires_at <= CURRENT_TIMESTAMP
  ORDER BY c_expires_at ASC
  LIMIT 50;
  ```
- Déclencher manuellement un balayage d'expiration (scope `payment:admin:request:write`) : `POST /admin/payment-requests/expire`.

## Opérations Prestataires (`t_payment_provider`, P03)

- Lister les prestataires non supprimés (actifs et inactifs) :
  ```sql
  SELECT c_id, c_code, c_provider_type, c_environment, c_active, c_configuration_reference, c_updated_at
  FROM t_payment_provider
  WHERE c_deleted = false
  ORDER BY c_environment, c_code;
  ```
- **Rotation de secrets** : ne jamais écrire de clé secrète dans `c_configuration_reference`. Mettre à jour `FLUTTERWAVE_SECRET_KEY` / `FLUTTERWAVE_WEBHOOK_SECRET_HASH` dans le gestionnaire de secrets / variables d'environnement, puis redémarrer (rolling restart) les instances pour recharger `PaymentProperties.providers.secrets`.
- **Circuit breaker ouvert** : lorsqu'un prestataire renvoie des erreurs réseau/5xx répétées, le circuit breaker Resilience4j s'ouvre (`PAYMENT_PROVIDER_CB_WAIT_SECONDS`, défaut `30s`) et `/payment-methods` cesse d'exposer le moyen comme disponible pendant l'ouverture. Ne jamais interpréter un appel bloqué/timeout comme un échec financier définitif (`UNCERTAIN` → vérifier via P08).

## Observabilité, métriques et alertes (§15.4)

- **Endpoint sécurisé** : `GET /actuator/metrics` et `GET /actuator/metrics/{name}` requièrent le scope `payment:admin:observability:read`. `/actuator/health` et `/actuator/info` restent publics avec `show-details: never`.
- **Corrélation** : chaque ligne de log inclut `%X{correlationId}` propagé par `CorrelationIdFilter` (`X-Correlation-Id`).
- **Gauges Micrometer exposées** (snapshot SQL caché `PAYMENT_OBSERVABILITY_METRICS_CACHE_SECONDS`, défaut `5s`) :
  - `payment.transactions.pending` — transactions actives en statut `PENDING`.
  - `payment.transactions.pending.uncertain` — transactions `PENDING` incertaines nécessitant une vérification P08.
  - `payment.transactions.failed` — transactions actives en statut `FAILED`.
  - `payment.outbox.pending` — événements en attente de publication dans `t_domain_event_outbox`.
  - `payment.outbox.dead_lettered` — événements en dead-letter dans `t_domain_event_outbox`.
  - `payment.inbox.quarantined` — événements Kafka entrants en quarantaine dans `t_inbox_event`.
  - `payment.notifications.failed` — webhooks prestataires en statut `FAILED`.
  - `payment.notifications.quarantined` — webhooks prestataires en statut `QUARANTINED`.
  - `payment.reconciliation.anomalies.open` — anomalies de rapprochement en statut `OPEN` ou `IN_REVIEW`.
  - `payment.provider.available` (tag `provider`) — `1.0` si le circuit breaker est opérationnel, `0.0` s'il est `OPEN` / `FORCED_OPEN`.
- **Seuils d'alerte recommandés** :
  - `payment.outbox.dead_lettered > 0` (critique : événement financier non publié).
  - `payment.inbox.quarantined > 0` ou `payment.notifications.quarantined > 0` (haute : intervention opérateur requise).
  - `payment.reconciliation.anomalies.open > 0` (haute : écart détecté à analyser).
  - `payment.provider.available == 0` (critique : prestataire indisponible / circuit breaker ouvert).
  - `payment.transactions.pending.uncertain` en croissance continue (moyenne/haute : lancer `POST /admin/reconciliation/verify-pending`).

## Tests et qualité

```bash
cd cm.josias.payment
./gradlew spotlessCheck
./gradlew clean test
./gradlew dataTest
./gradlew e2eTest
./gradlew build
```
