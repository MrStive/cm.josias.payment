# ADR 0002 — Portage local `platform-libs/` (`0.2.0-SNAPSHOT`)

- **Statut** : Accepté
- **Date** : 2026-12-23

## Contexte

Les artefacts `com.domeni.kapita:kapita-*:0.1.2-SNAPSHOT` ciblent Spring Boot 3.4 / Jackson 2. Le module `kapita-kafka-outbox-starter` n'a pas de source et est compilé Boot 3.4.

## Décision

- Embarquer `platform-libs/` à la racine du dépôt (copie directe de la version validée Boot 4.1 issue de `cm.macite.invoicing/platform-libs`), sous version **`0.2.0-SNAPSHOT`** et packages Java inchangés (`com.domeni.kapita.*`).
- Ne jamais modifier ni écraser les artefacts `0.1.2-SNAPSHOT`.
- Exclure explicitement `spring-boot-hibernate` et `hibernate-core` dans `kapita-jpa-eclipselink-starter`.
- Implémenter l'inbox en JDBC atomique (`JdbcInboundEventInbox` avec `ON CONFLICT (c_id) DO NOTHING`, `REQUIRES_NEW` sur échec, quarantaine immédiate pour les payloads invalides ou types inconnus).
- Implémenter l'outbox transactionnel directement dans l'application (`JdbcDomainEventOutbox`, `DomainEventOutboxStore`, `DomainEventOutboxRelay`), sans dépendre de `kapita-kafka-outbox-starter`.

## Conséquences

- Avant de builder l'application, exécuter `./gradlew -p ../platform-libs clean build publishToMavenLocal`.
- Les améliorations amont de `kapita-kafka-inbound-autoconfigure` (métadonnées `eventId`, `eventVersion`, `aggregateVersion` sur `InboundEventContext` / `InboundEventEnvelope`) sont déjà intégrées.
