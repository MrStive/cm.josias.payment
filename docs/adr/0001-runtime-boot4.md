# ADR 0001 — Runtime Spring Boot 4.1 / Java 25 / Gradle 9.5.1

- **Statut** : Accepté
- **Date** : 2026-12-23

## Contexte

Le socle `cm.josias.payment` doit aligner la pile technique sur la ligne Spring Boot 4 déjà validée dans `cm.macite.invoicing`, avec EclipseLink 5, Liquibase 5 et Jackson 3, sans mélanger d'artefacts Spring Boot 3.4.

## Décision

- Runtime : **Spring Boot 4.1.0**, **Java 25** (`~/.sdkman/candidates/java/25-tem`), **Gradle 9.5.1**.
- Persistance : **EclipseLink 5.0.3** + **Jakarta Persistence 3.2**, **Liquibase 5.0.3** (changelogs XML).
- Sérialisation : **Jackson 3** (`tools.jackson.databind.*`) ; annotations `com.fasterxml.jackson.annotation.*`.
- BOM unique `com.domeni.kapita:kapita-platform-bom:0.2.0-SNAPSHOT` ; pas de `io.spring.dependency-management`.
- Tests : JUnit 6 (`test` unitaire, `dataTest` Testcontainers PostgreSQL 17, `e2eTest` Cucumber 7.34.3 CLI + Testcontainers PostgreSQL 17 & Kafka).

## Conséquences

- Aucune dépendance Hibernate ni Boot 3.4 n'est autorisée sur le classpath.
- Le plugin Gradle `io.spring.dependency-management` reste banni pour éviter les conflits de gestion de versions avec `java-platform`.
