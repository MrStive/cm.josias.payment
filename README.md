# `cm.josias.payment`

Microservice **Payment** générique, indépendant et multi-applications (**Spring Boot 4.1.0 / Java 25 / Gradle 9.5.1**), basé sur les conventions et bonnes pratiques de `cm.macite.rental` et le cahier des spécifications [documentation.txt](cm.josias.payment/specs/openapi/documentation.txt) (v2.0, P01–P09).

> La tranche de fumée temporaire `Demo` a été supprimée en T3 (P01) conformément à [ADR 0003](docs/adr/0003-demo-smoke-slice.md).

## Structure du dépôt

- `platform-libs/` — portage Boot 4.1 (`0.2.0-SNAPSHOT`) des starters `com.domeni.kapita:kapita-*` (BOM, domain entity core, JWT security, EclipseLink 5 JPA, Kafka inbound + JDBC inbox).
- `cm.josias.payment/` — application Spring Boot 4.1.0 (OpenAPI-first, Liquibase 5, outbox transactionnel, `CorrelationIdFilter`, gardes d'architecture, Cucumber CLI).
- `docs/` — [architecture](docs/architecture.md), [catalogue d'événements](docs/event-catalog.md), [variables d'environnement](docs/environment-variables.md), [runbook](docs/runbook.md), ADRs (`docs/adr/0001` à `0005`).
- Périmètre fonctionnel implémenté : **P01 à P09** complets (demandes, transactions électroniques 2 phases, prestataires/Flutterwave v3, cycle de vie & historique, paiements manuels, webhooks & quarantaine, remboursements totaux/partiels, vérification & rapprochement global, sécurité/isolation/idempotence/audit/observabilité).
- [AGENTS.md](AGENTS.md), [cm.josias.payment/AGENTS.md](cm.josias.payment/AGENTS.md), [.ai/guidelines.md](.ai/guidelines.md) et `.agents/skills/payment-{architecture,domain,liquibase,security-performance,testing,review}/SKILL.md` — gouvernance, conventions et playbooks.

## Prérequis

- JDK 25 (`~/.sdkman/candidates/java/25-tem`)
- Docker (requis pour `dataTest` et `e2eTest`)
- Accès Maven Central

## Commandes (depuis `cm.josias.payment/`)

```bash
./gradlew -p ../platform-libs clean build publishToMavenLocal
./gradlew spotlessApply && ./gradlew spotlessCheck
./gradlew test
./gradlew dataTest
./gradlew e2eTest
./gradlew build
./gradlew bootRun --args='--spring.profiles.active=local'
```

## Variables d'environnement

Voir [docs/environment-variables.md](docs/environment-variables.md).
