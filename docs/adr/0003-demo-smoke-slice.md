# ADR 0003 — Tranche de fumée technique `Demo` (temporaire, à supprimer)

- **Statut** : Supprimé (exécuté en T3 / P01)
- **Date** : 2026-12-23 (suppression : 2026-12-31)

## Contexte

Le socle architectural `cm.josias.payment` ne doit contenir aucune logique métier de paiement. Une tranche verticale technique `Demo` valide de bout en bout OpenAPI, sécurité JWT/scopes, use cases transactionnels, EclipseLink 5, Liquibase 5, outbox transactionnel, inbox JDBC, idempotence, quarantaine et tests (`test`, `dataTest`, `e2eTest`).

## Décision

Conserver `Demo` uniquement comme tranche de fumée technique. **Supprimer entièrement** cette tranche dès l'introduction du premier agrégat métier de paiement (en conservant le socle transverse).

## Inventaire exhaustif des fichiers à supprimer

### Spécifications OpenAPI
- `cm.josias.payment/specs/openapi/inbound/main.yaml` (retirer `/demos*` et schémas `Demo*` — remplacer par le premier contrat métier)
- `cm.josias.payment/specs/openapi/inbound/inbound-events.yaml` (retirer `DEMO_SYNC_REQUESTED` et `DemoSyncRequestedEventDTO`)
- `cm.josias.payment/specs/openapi/outbound/domain-events.yaml` (retirer `DEMO_CREATED`/`DEMO_UPDATED`/`DEMO_DELETED` et `Demo*EventDTO`)

### Domaine
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/Demo.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoId.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoName.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoDescription.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoReference.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoCreatedEvent.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoUpdatedEvent.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoDeletedEvent.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoNotFoundException.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/domain/demo/DemoAlreadyExistsException.java`
- Nettoyer `DEMO`, `PATH_DEMOS`, `PATH_DEMO_ID` dans `domain/Constants.java` et `PAYMENT_404_000` / `PAYMENT_409_000` dans `domain/ErrorCodes.java`.

### Application
- `cm.josias.payment/src/main/java/cm/josias/payment/application/outbound/DemoRepository.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/views/DemoView.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/usecase/CreateDemoUseCase.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/usecase/GetAllDemoUseCase.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/usecase/GetDemoByIdUseCase.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/usecase/UpdateDemoUseCase.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/usecase/DeleteDemoUseCase.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/application/usecase/SyncDemoUseCase.java`
- Nettoyer les méthodes `publishDemo*` dans `application/outbound/DomainEventPublisher.java` et `generateForDemo` dans `ReferenceGenerator.java`.

### Adapters & Config
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/rest/inbound/DemoController.java`
- Nettoyer `RestMapper.java` et les handlers `Demo*` dans `ApiExceptionHandler.java`.
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/persistence/jpa/outbound/DemoJpa.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/persistence/jpa/outbound/DemoSpringRepository.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/persistence/jpa/outbound/JpaDemoRepository.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/persistence/jpa/outbound/DemoJpaConfiguration.java` (conserver `@EntityScan` / `@EnableKapitaJpaRepositories` dans une config JPA métier)
- Nettoyer `JpaMapper.java`.
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/inbound/messaging/DemoInboundEventConsumer.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/inbound/messaging/DemoSyncRequestedEventHandler.java`
- `cm.josias.payment/src/main/java/cm/josias/payment/adapter/inbound/messaging/DemoInboundEventMapper.java`
- Nettoyer `adapter/outbound/messaging/DomainEventContractMapper.java`, `OutboxDomainEventPublisher.java`, `adapter/outbound/UuidReferenceGenerator.java`, `adapter/common/IdMappers.java`.
- Nettoyer `config/Scopes.java`, `config/SecurityConfig.java`, `config/SpringBeans.java`, `config/PaymentProperties.java` (`inboundTopic`).

### Base de données (forward-only)
- Ne **jamais** modifier `internal/v-0.xml` déjà appliqué en environnement persistant.
- Ajouter un nouveau changeset `internal/v-N.xml` qui exécute `<dropTable tableName="t_demo"/>` une fois les références supprimées.

### Tests
- `cm.josias.payment/src/test/java/cm/josias/payment/domain/demo/DemoTest.java`
- `cm.josias.payment/src/test/java/cm/josias/payment/application/usecase/{Create,Update,Delete,Read,Sync}DemoUseCase*Test.java`
- `cm.josias.payment/src/test/java/cm/josias/payment/adapter/rest/inbound/{ApiExceptionHandlerTest,RestMapperTest}.java` (adapter `ApiExceptionHandlerTest` au lieu de le supprimer)
- `cm.josias.payment/src/test/java/cm/josias/payment/adapter/persistence/jpa/outbound/JpaMapperTest.java`
- `cm.josias.payment/src/test/java/cm/josias/payment/adapter/inbound/messaging/DemoSyncRequestedEventHandlerTest.java`
- `cm.josias.payment/src/test/java/cm/josias/payment/data/LiquibaseAndJpaDataTest.java` (conserver la vérification des tables Liquibase core)
- `cm.josias.payment/src/test/java/cm/josias/payment/e2e/steps/DemoSteps.java` et adapter `EventSteps.java`, `SecuritySteps.java`, `src/test/resources/cm/josias/payment/e2e/features/*.feature`.

### Build & Documentation
- Retirer/renommer les tâches/filtres `Demo*` dans `cm.josias.payment/build.gradle.kts` (`modelFilesConstrainedTo`, `onlyIf` sur `DemoApi.java`, etc.).
- Mettre à jour `docs/event-catalog.md`, `AGENTS.md`, `README.md`.
