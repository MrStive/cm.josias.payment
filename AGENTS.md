# Workspace project guidance — `cm.josias.payment`

Ce dépôt contient :
- `platform-libs/` — portage local Boot 4.1 des starters `com.domeni.kapita:kapita-*:0.2.0-SNAPSHOT` (ligne Boot 4 ; ne jamais toucher `0.1.2-SNAPSHOT`).
- `cm.josias.payment/` — microservice **Payment** (Java 25 / Spring Boot 4.1.0 / Gradle 9.5.1).

Avant toute modification (code, contrat OpenAPI, migration Liquibase, sécurité, performance, test ou revue), lire dans l'ordre :
1. [cm.josias.payment/specs/openapi/documentation.txt](cm.josias.payment/specs/openapi/documentation.txt) — cahier des spécifications fonctionnelles v2.0 (P01 à P09).
2. [cm.josias.payment/AGENTS.md](cm.josias.payment/AGENTS.md) — règles obligatoires du module.
3. [.ai/guidelines.md](.ai/guidelines.md) — référence détaillée d'architecture et de conventions (§1–§10).
4. Les skills applicables sous [.agents/skills/](.agents/skills/) : `payment-architecture`, `payment-domain`, `payment-liquibase`, `payment-security-performance`, `payment-testing`, `payment-review`.
5. Les ADRs sous [docs/adr/](docs/adr/) — notamment [ADR 0003](docs/adr/0003-demo-smoke-slice.md) (tranche `Demo` temporaire) et [ADR 0004](docs/adr/0004-payment-business-decisions.md) (arbitrages §17).

## Commandes principales (depuis `cm.josias.payment/`)

```bash
./gradlew -p ../platform-libs clean build publishToMavenLocal
./gradlew spotlessApply && ./gradlew spotlessCheck
./gradlew test          # Unitaires + gardes d'architecture (exclut data et e2e)
./gradlew dataTest      # PostgreSQL 17 Testcontainers (sans ignoreFailures)
./gradlew e2eTest       # Cucumber CLI + Postgres 17 + Kafka Testcontainers
./gradlew build
./gradlew bootRun --args='--spring.profiles.active=local'
```

> **Important** : l'agrégat `Demo` actuel est une **tranche de fumée technique temporaire**, pas du métier de paiement. Ne jamais en extrapoler de règles métier.
