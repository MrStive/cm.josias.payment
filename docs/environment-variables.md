# Variables d'environnement — `cm.josias.payment`

| Variable | Défaut | Description |
|---|---|---|
| `DB_VENDOR` | `postgresql` | Protocole JDBC |
| `DB_HOST` | `localhost` | Hôte PostgreSQL |
| `DB_PORT` | `5432` | Port PostgreSQL |
| `DB_DATABASE` | `payment` | Nom de la base |
| `DB_USER` | `postgres` | Utilisateur DB |
| `DB_USER_PASSWORD` | `postgres` | Mot de passe DB |
| `DB_JDBC_DRIVER_CLASS_NAME` | `org.postgresql.Driver` | Driver JDBC |
| `LIQUIBASE_CONTEXT` | *(vide)* | Contexte Liquibase (`e2e` uniquement en test) |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Brokers Kafka |
| `KAFKA_CONSUMER_GROUP_ID` | `payment` | Groupe consommateur Kafka |
| `JWT_ISSUER_URI` | `http://auth-service.local` | Issuer attendu dans les JWT |
| `JWT_AUDIENCE` | `payment-api` | Audience attendue dans les JWT |
| `JWT_PUBLIC_KEY_LOCATION` | `classpath:security/jwt-public.pem` | Clé publique RSA (PEM) pour valider RS256 |
| `KAPITA_KAFKA_INBOUND_MAX_ATTEMPTS` | `3` | Nombre max de tentatives inbox avant quarantaine |
| `PAYMENT_DOMAIN_EVENTS_TOPIC` | `payment.domain.events` | Topic Kafka des événements sortants |
| `PAYMENT_INBOUND_TOPIC` | `payment.inbound.events` | Topic Kafka des événements entrants |
| `PAYMENT_OUTBOX_ENABLED` | `true` | Active le relay outbox |
| `PAYMENT_OUTBOX_POLL_DELAY_MS` | `1000` | Délai de polling outbox (ms) |
| `PAYMENT_OUTBOX_MAX_ATTEMPTS` | `10` | Tentatives max avant dead-letter outbox |
| `PAYMENT_OUTBOX_CLAIM_LIMIT` | `10` | Taille de lot claim outbox |
| `PAYMENT_OUTBOX_CLAIM_LEASE_SECONDS` | `300` | Durée de lease d'un claim outbox (s) |
| `PAYMENT_OUTBOX_SEND_TIMEOUT_SECONDS` | `10` | Timeout d'envoi Kafka outbox (s) |
| `PAYMENT_OBSERVABILITY_METRICS_CACHE_SECONDS` | `5` | Durée de cache en mémoire du snapshot des métriques opérationnelles (s) |
| `PAYMENT_SUPPORTED_CURRENCIES` | `XAF` | Devises ISO-4217 supportées (liste séparée par virgules) |
| `PAYMENT_IDEMPOTENCY_TTL_HOURS` | `24` | Durée de conservation des clés d'idempotence (heures) |
| `PAYMENT_REQUEST_DEFAULT_EXPIRATION_HOURS` | `24` | Durée de validité par défaut d'une `PaymentRequest` (heures) |
| `PAYMENT_REQUEST_EXPIRATION_SWEEP_ENABLED` | `true` | Active le scheduler d'expiration des demandes `OPEN` échues |
| `PAYMENT_REQUEST_EXPIRATION_SWEEP_DELAY_MS` | `60000` | Délai entre deux passages du scheduler d'expiration (ms) |
| `PAYMENT_REQUEST_EXPIRATION_BATCH_SIZE` | `100` | Taille maximale de lot traitée par le scheduler d'expiration |
| `PAYMENT_TX_MOMO_EXPIRATION_MINUTES` | `15` | Durée de validité d'une transaction Mobile Money (minutes) |
| `PAYMENT_TX_CARD_EXPIRATION_MINUTES` | `30` | Durée de validité d'une transaction carte hébergée (minutes) |
| `PAYMENT_TX_DEFAULT_EXPIRATION_MINUTES` | `30` | Durée de validité par défaut d'une transaction électronique (minutes) |
| `PAYMENT_REFUNDS_MANUAL_EVIDENCE_REQUIRED` | `false` | Rend obligatoire le justificatif sur `POST /refunds/manual` ([ADR 0004](adr/0004-payment-business-decisions.md)) |
| `PAYMENT_ACTIVE_ENVIRONMENT` | `SANDBOX` | Environnement prestataire actif (`SANDBOX` ou `PRODUCTION`) |
| `PAYMENT_PROVIDER_CONNECT_TIMEOUT_MS` | `3000` | Timeout de connexion HTTP vers les prestataires (ms) |
| `PAYMENT_PROVIDER_READ_TIMEOUT_MS` | `8000` | Timeout de lecture HTTP vers les prestataires (ms) |
| `PAYMENT_PROVIDER_CB_FAILURE_RATE` | `50` | Seuil de taux d'échec Resilience4j pour ouvrir le circuit breaker (%) |
| `PAYMENT_PROVIDER_CB_MIN_CALLS` | `4` | Nombre minimal d'appels avant évaluation du circuit breaker |
| `PAYMENT_PROVIDER_CB_WAIT_SECONDS` | `30` | Durée d'ouverture du circuit breaker avant passage en `HALF_OPEN` (s) |
| `PAYMENT_PROVIDER_READ_RETRY_MAX_ATTEMPTS` | `2` | Nombre max de tentatives Resilience4j sur lectures `GET` idempotentes uniquement |
| `PAYMENT_PROVIDER_READ_RETRY_WAIT_MS` | `200` | Délai entre deux retries `GET` vers un prestataire (ms) |
| `FLUTTERWAVE_SECRET_KEY` | *(vide)* | Clé secrète API Flutterwave v3 (Bearer token, jamais stockée en base ni loguée) |
| `FLUTTERWAVE_WEBHOOK_SECRET_HASH` | *(vide)* | Secret `verif-hash` des webhooks Flutterwave v3 (comparaison en temps constant) |
| `KAPITA_PLATFORM_VERSION` | `0.2.0-SNAPSHOT` | Version du BOM/starters `platform-libs` |

> **Sécurité secrets** : `t_payment_provider.c_configuration_reference` ne contient que des références opaques (`env:...`, `secret:...`, `vault:...`). Les secrets réels sont injectés via les variables d'environnement ci-dessus (voir [ADR 0005](adr/0005-flutterwave-v3-provider-integration.md)).
