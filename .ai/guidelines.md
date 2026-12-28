# Guidelines — `cm.josias.payment`

Référence détaillée des règles d'architecture, domaine, persistance, messaging, connecteurs prestataires, sécurité, performance et tests pour le microservice **Payment** (Spring Boot 4.1.0 / Java 25 / Gradle 9.5.1). Les skills sous `.agents/skills/` s'appuient sur ces sections.

---

## §1. Frontières hexagonales et carte des packages

- `domain/` → **JDK + JSpecify uniquement**. Aucun import Spring, Jakarta Persistence, Kafka, Jackson ou OpenAPI. Contient les agrégats, value objects, événements de domaine, règles métier, transitions d'état et exceptions (`DomainException`, `ErrorCode`, `ErrorCodes`).
- `application/` → `domain/` uniquement. Aucun `@Service`, `@Component`, `@Autowired`.
  - `application/usecase/` : use cases à responsabilité unique (un par action), constructeurs explicites, câblés dans `config/SpringBeans`, annotés `@TransactionalUseCase` pour les commandes.
  - `application/outbound/` : ports sortants abstraits (repositories, outbox, audit, historique, idempotence, `provider/*`).
  - `application/views/` : projections / vues de lecture (jamais d'entité JPA ni de DTO généré).
- `adapter/rest/inbound/` : contrôleurs implémentant les interfaces OpenAPI `*Api`, `RestMapper` (MapStruct), `CorrelationIdFilter`, `ApiExceptionHandler`, `ApiError`. Aucune logique métier.
- `adapter/persistence/jpa/outbound/` : entités JPA/EclipseLink (`SoftDeleteJpaEntity` ou append-only allowlisté), repositories Spring Data confinés ici, `JpaMapper`, configuration `@EntityScan` + `@EnableKapitaJpaRepositories`.
- `adapter/inbound/messaging/` : consommateurs `@KafkaListener` (factory `KafkaInboundBeanNames.LISTENER_CONTAINER_FACTORY`), `InboundEventHandler<T>`, mappers MapStruct entrants.
- `adapter/outbound/messaging/` : `OutboxDomainEventPublisher`, `DomainEventContractMapper`, `JdbcDomainEventOutbox`, `DomainEventOutboxStore`, `DomainEventOutboxRelay`.
- `adapter/outbound/provider/<provider>/` : connecteurs prestataires indépendants implémentant les ports de P03 (timeouts, retries bornés, circuit breaker, normalisation des erreurs).
- `config/` : `SecurityConfig`, `Scopes`, `SpringBeans`, `TransactionalUseCaseConfiguration`, `PaymentProperties` (`@ConfigurationProperties`).

---

## §2. Vision Payment et principes non négociables

Source fonctionnelle : `cm.josias.payment/specs/openapi/documentation.txt` (v2.0, P01–P09).

- Infrastructure de paiement **générique, indépendante et multi-applications**.
- Aucun concept métier client : pas de profils métier, rôles métier, clients, produits, services vendus, commandes, factures, abonnements, baux, contrats, dettes, soldes commerciaux ni règles tarifaires.
- Références opaques : `externalReference`, `payerReference`, `recordedBy`, `requestedBy`, `sourceSystem`, `description` sont conservées et restituées sans interprétation ni transformation.
- Aucune donnée sensible de carte bancaire stockée (pages hébergées / composants sécurisés du prestataire uniquement).
- Une demande de paiement (P01) ou un enregistrement manuel (P05) ne vaut jamais confirmation que les fonds ont été reçus/transférés.
- Une réponse d'initialisation, un timeout ou une absence de notification ne vaut **jamais** échec ni succès confirmé : toute transaction incertaine (`PENDING`) doit être vérifiée (P08) avant conclusion ou nouvelle tentative.
- Une notification non authentifiée ne confirme jamais une transaction.
- Une transaction `SUCCEEDED` ne repasse jamais en `FAILED` suite à une notification tardive ou incohérente.
- Les remboursements sont suivis séparément du paiement initial ; le cumul ne dépasse jamais le montant initial.
- Les traces d'audit (`PaymentAuditLog`) et l'historique d'états (`PaymentStatusHistory`) sont immuables (append-only) et non modifiables par les applications clientes.

---

## §3. Contrats OpenAPI, corrélation et erreurs

- Spec-first obligatoire : `specs/openapi/inbound/main.yaml` (REST), `specs/openapi/inbound/inbound-events.yaml` (Kafka entrants), `specs/openapi/outbound/domain-events.yaml` (Kafka sortants).
- Ne jamais éditer `build/generated/**` ni `bin/`.
- `CorrelationIdFilter` propage `X-Correlation-Id` (UUID validé ou généré) dans `MDC["correlationId"]` et l'en-tête HTTP de réponse, puis nettoie le MDC dans `finally`.
- Erreurs unifiées via `ApiExceptionHandler` et `ApiError` (`code`, `message`, `timestamp`, `path`, `traceId`). Format des codes domaine : `PAYMENT-<http>-<seq>`.

---

## §4. Modélisation domaine, `@TransactionalUseCase` et appels prestataires

- Identifiants et value objects validés dans leur constructeur ; invariants dans le domaine, jamais dans les contrôleurs, DTOs, mappers ou entités JPA.
- `@TransactionalUseCase` est appliqué par advisor AOP (`TransactionalUseCaseConfiguration`, `PROPAGATION_REQUIRED`), vérifié par `TransactionalUseCaseConfigurationTest`.
- **Frontière transactionnelle en 2 phases pour tout appel HTTP distant vers un prestataire** (ne jamais bloquer une connexion DB pendant un appel réseau) :
  1. **TX 1 (courte)** : vérifier l'idempotence et l'isolation `applicationId`, créer/persister la tentative (`INITIATED` ou `PENDING`) + historique initial.
  2. **Hors TX** : appeler le connecteur prestataire (timeout, retries bornés, circuit breaker).
  3. **TX 2 (courte)** : enregistrer la référence prestataire et le résultat normalisé (un timeout laisse la transaction en `PENDING`), `PaymentStatusHistory`, `PaymentAuditLog` et l'événement outbox.
- Constructeur primaire annoté `@Autowired` lorsqu'un bean Spring expose un second constructeur pour les tests.

---

## §5. Persistance (EclipseLink 5.0.3, JPA 3.2, Liquibase 5.0.3)

- Repositories Spring Data confinés à `adapter/persistence/jpa/outbound/`. Jamais d'entité JPA exposée en REST ni dans `application/`.
- Conventions SQL : tables `t_*`, colonnes `c_*`, soft-delete `c_deleted` (booléen, défaut `false`), verrouillage optimiste `c_version` (`@Version`).
- Les tables d'audit/historique immuables (append-only) ne doivent pas être soft-deletées ; toute entité append-only doit être explicitement justifiée par ADR et listée dans `SoftDeleteQueryCoverageTest`.
- **Mise à jour JPA** : toujours charger l'entité managée par identifiant, muter uniquement les champs modifiables via un mapper dédié, puis sauvegarder cette instance. Interdit : `save(toJpa(domain))`.
- **Règles JPQL / EclipseLink 5** (issues du retour d'expérience `cm.macite.rental`) :
  - Ne pas utiliser `nativeQuery = true` pour des projections interface ou `Tuple` (non supporté par EclipseLink) : utiliser JPQL.
  - Dans une projection JPQL, ne pas projeter un booléen calculé par `CASE ... AS flag` (EclipseLink l'ignore) : projeter un compteur scalaire et dériver le booléen dans la vue.
  - Ne jamais aliaser une projection avec le mot réservé JPQL `type`.
  - Écrire `ORDER BY` explicitement en JPQL et passer un `PageRequest` non trié lorsque la requête comporte plusieurs alias.
  - Toujours borner les listes avec `PageSpec` (plafond `100`) et un ordre déterministe.
- **Soft-delete** : `SoftDeleteJpaEntity` applique `@AdditionalCriteria("this.deleted = false")` ; toute requête SQL native doit filtrer explicitement `c_deleted = false`. Contrôlé automatiquement par `SoftDeleteQueryCoverageTest`.
- **Liquibase XML forward-only** : `master.xml` + `internal/v-N.xml` (`PAYMENT-<ticket>:<seq>`). Ne jamais réécrire un changeset appliqué. Séparer schéma et fixtures via `context="e2e"`. **Ne jamais** terminer un `valueDate` par `Z` (ex. utiliser `2026-12-23T10:30:00`, pas `2026-12-23T10:30:00Z`, sinon PostgreSQL rejette la valeur non quotée).
- `spring.jpa.open-in-view=false`, `eclipselink.ddl-generation=none`, `eclipselink.weaving=false`. Zéro Hibernate ORM sur le classpath.

---

## §6. Outbox, Inbox et Notifications prestataires

- Enveloppe canonique (entrante et sortante) : `{eventId, eventType, aggregateId, occurredAt, payload}`.
- **Sortant (Transactional Outbox)** : jamais de `KafkaTemplate` dans un use case ou contrôleur. L'état métier et l'événement dans `t_domain_event_outbox` sont écrits dans la même transaction. `DomainEventOutboxRelay` utilise `FOR UPDATE SKIP LOCKED`, clé Kafka `aggregateId`, backoff exponentiel et dead-letter (`c_dead_lettered_at`) après `maxAttempts`.
- **Entrant Kafka (Inbox JDBC atomique)** : `JdbcInboundEventInbox` (`INSERT INTO t_inbox_event ... ON CONFLICT (c_id) DO NOTHING`). Happy path atomique (`PROCESSING` → handler → `PROCESSED`). Échec enregistré en `REQUIRES_NEW` sans laisser de ligne `PROCESSING` orpheline. Type inconnu ou payload illisible → `QUARANTINED` + acquittement.
- **Callbacks/Webhooks prestataires (P06)** : persistance brute systématique dans `t_payment_notification` **avant** tout traitement métier, authentification stricte par le connecteur prestataire, contrôles montant/devise/référence/état, déduplication, quarantaine des erreurs définitives et reprise des échecs transitoires.

---

## §7. Connecteurs prestataires (P03)

- Chaque prestataire est isolé derrière des ports communs dans `application/outbound/provider/` (initialisation, consultation de statut, remboursement, vérification des notifications, normalisation des réponses/erreurs).
- L'ajout d'un prestataire ne modifie pas le cœur métier.
- Agrégateur principal retenu : **Flutterwave API v3** (`specs/openapi/outbound/flutterwave-v3.yaml`, voir `docs/adr/0005-flutterwave-v3-provider-integration.md`). Route webhook dédiée `/webhooks/{providerCode}` (`/webhooks/flutterwave`), comparaison à temps constant de `verif-hash` (`MessageDigest.isEqual`), acquittement rapide (`< 60s`), **vérification serveur obligatoire** (`GET /v3/transactions/{id}/verify` ou `verify_by_reference`) avant toute confirmation `SUCCEEDED`.
- Secrets externes (variables d'env / gestionnaire de secrets) référencés par `configurationReference` ; jamais stockés en clair en base ni exposés dans les API, erreurs ou logs.
- Timeouts configurables, retries bornés avec backoff, circuit breaker isolé par prestataire (une panne d'un prestataire n'affecte pas les autres).
- Une transaction conserve la référence/snapshot du prestataire utilisé ; modifier la configuration n'altère jamais l'historique.

---

## §8. Sécurité, Isolation multi-applications, Idempotence et Audit

- JWT Resource Server stateless (RS256 : issuer, audience, clé publique externe). Deny-by-default (`anyRequest().denyAll()`). Seuls `/actuator/health`, `/actuator/health/**` et `/actuator/info` sont publics (sans `show-details`).
- Chaîne de sécurité **séparée** pour les callbacks prestataires (authentification par signature/HMAC, pas de JWT client).
- `applicationId` provient **exclusivement** du contexte JWT authentifié (claim `application_id`, fallback documenté dans ADR 0004), jamais du corps de la requête.
- Isolation appliquée **dans la requête de persistance** (pas seulement dans le contrôleur). Accès inter-applications refusé en `404 Not Found` (anti-énumération).
- Idempotence persistante sur toute opération sensible : portée `(applicationId, operation, idempotencyKey)`, hash du payload (rejeu identique → réponse rejouée ; payload différent → conflit), contrainte unique en base en dernier rempart.
- Aucune clé privée hors `src/test/resources/`. Aucun token, secret, donnée de carte ou donnée sensible dans les logs ou réponses d'erreur.
- `PaymentAuditLog` append-only pour chaque action sensible (opération, application, acteur, type d'action, date, avant/après, motif, référence prestataire).

---

## §9. Build, BOM et outillage

- Runtime verrouillé : Spring Boot **4.1.0**, Java **25**, Gradle **9.5.1**, EclipseLink **5.0.3**, Liquibase **5.0.3**.
- BOM unique : `com.domeni.kapita:kapita-platform-bom:0.2.0-SNAPSHOT` (ligne Boot 4 ; ne pas toucher `0.1.2-SNAPSHOT`).
- Interdit : `io.spring.dependency-management`, artefacts Boot `3.4.*`, `hibernate-core`/`spring-boot-hibernate`, `kapita-kafka-outbox-starter`, `com.fasterxml.jackson.databind.*` (`tools.jackson.databind.*` partout ; `com.fasterxml.jackson.annotation.*` autorisé).
- Formatage imposé par Spotless (`google-java-format` 1.30.0, `ktlint` 1.5.0, XML, YAML clés triées, Gherkin).

---

## §10. Stratégie de tests (3 niveaux) et revue finale

1. **Unit (`./gradlew test`, exclut `data` et `e2e`)** : domaine (invariants, matrices de transitions), use cases (Mockito BDD + AssertJ, idempotence, événements), mappers MapStruct, `ApiExceptionHandler`, `CorrelationIdFilter`, handlers entrants, gardes d'architecture (`SoftDeleteQueryCoverageTest`, `TransactionalUseCaseConfigurationTest`).
2. **Data (`./gradlew dataTest`, `@Tag("data")`, profil `data`, Testcontainers PostgreSQL 17, sans `ignoreFailures`)** : migrations Liquibase depuis base vide, mappings JPA, contraintes d'unicité, soft-delete (y compris requêtes natives), outbox (claim concurrent `SKIP LOCKED`, backoff, reprise après échec, dead-letter), inbox (`ON CONFLICT`, concurrence, échec sans `PROCESSING` orpheline, quarantaine).
3. **E2E (`./gradlew e2eTest`, Cucumber `7.34.3` CLI, profil `e2e`, Testcontainers Postgres 17 + Kafka + simulateur/WireMock)** : scénarios A–H (§14), critères §16, sécurité (401/403/isolation 404/2xx), idempotence, callbacks prestataires. Attente bornée via Awaitility.
- Interdit : `ignoreFailures = true`. Toujours inspecter les rapports XML/JSON (`build/test-results/{test,dataTest}/`, `build/cucumber-reports/`).
- Chaque changement se conclut par une revue selon `.agents/skills/payment-review/SKILL.md`.
