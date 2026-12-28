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

## Tests et qualité

```bash
cd cm.josias.payment
./gradlew spotlessCheck
./gradlew clean test
./gradlew dataTest
./gradlew e2eTest
./gradlew build
```
