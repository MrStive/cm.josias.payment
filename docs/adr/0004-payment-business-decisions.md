# ADR 0004 — Arbitrages initiaux (§17 du cahier des charges Payment)

- **Statut** : Proposé (valeurs par défaut conservatrices isolées par configuration/politiques — à confirmer avec le métier avant gel définitif de chaque contrat API)
- **Date** : 2026-12-28
- **Source** : `cm.josias.payment/specs/openapi/documentation.txt` (v2.0, §17)

## Contexte

Le cahier des charges Payment liste 11 décisions métier à arbitrer avant de figer définitivement les contrats API (P01–P08), auxquelles s'ajoutent 2 conventions techniques structurantes (P09 & structure des packages). Conformément au principe de ne pas trancher silencieusement, ce document consigne pour chaque point une **option par défaut conservatrice** et le point d'isolation technique permettant de la faire évoluer sans réécrire le cœur métier.

## Décisions par défaut retenues

| # | Sujet (§17) | Option par défaut conservatrice | Point d'isolation / évolution |
|---|---|---|---|
| 1 | **Validation manuelle (P05)** | Statut initial `RECORDED` immédiat par défaut ; option explicite `requiresValidation: true` permettant à l'application cliente de demander `PENDING_VALIDATION -> VALIDATED / REJECTED`. | Flag contractuel sur `POST /manual-payments` + politique domaine dédiée. |
| 2 | **Correction de paiement manuel (P05)** | Correction tracée avec conservation avant/après, motif, auteur, horodatage et publication `PaymentRecordCorrected` ; aucune suppression silencieuse. Pas d'écriture compensatoire automatique. | Use case dédié `CorrectManualPaymentUseCase` isolé ; une opération compensatoire peut être ajoutée ultérieurement sans casser l'historique. |
| 3 | **Justificatif de remboursement manuel (P07)** | `evidence` facultatif par défaut, mais **rendable obligatoire par configuration** (`payment.refunds.manual-evidence-required: false`), toujours rattaché et audité s'il est fourni. | `PaymentProperties.Refunds` + invariant dans le use case de remboursement manuel. |
| 4 | **Frais de transaction prestataire (P02/P07)** | Conserver `providerFeeAmount` (nullable, dans la devise de la transaction) lorsqu'il est retourné par le prestataire (ex. Flutterwave `app_fee`/`merchant_fee`, cf. [ADR 0005](0005-flutterwave-v3-provider-integration.md)), sans aucun calcul tarifaire métier. | Champ optionnel sur `PaymentTransaction` / `Refund` + port connecteur. |
| 5 | **Qui supporte les frais** | Champ technique déclaratif optionnel `feeBearer` (`MERCHANT` par défaut, ou `PAYER`) stocké et transmis sans règle commerciale calculée par Payment. | Value object / enum technique dans `domain/common/`. |
| 6 | **Multi-devise au lancement (P01/P03)** | `XAF` uniquement activée par défaut via configuration (`payment.supported-currencies: [XAF]`). Compatible avec le profil Flutterwave CM/XAF ([ADR 0005](0005-flutterwave-v3-provider-integration.md)). | Validation `CurrencyCode` pilotée par `PaymentProperties` (aucun code de devise figé en dur dans l'agrégat). |
| 7 | **Paiement partiel sur une demande (P01/P04)** | **1 seule transaction `SUCCEEDED`** par `PaymentRequest`. Plusieurs tentatives autorisées après `FAILED`/`CANCELLED`/`EXPIRED`, mais refusées tant qu'une tentative `PENDING` incertaine existe (vérification P08 préalable). | Politique domaine `PaymentRequestAttemptPolicy` permettant d'ouvrir le multi-paiement partiel plus tard. |
| 8 | **Durées d'expiration (P01/P04/P08)** | Configurables : `PaymentRequest` = `24h` (surchargeable par `expiresAt`) ; transaction `PENDING` = `15m` (Mobile Money) / `30m` (Carte), déclenchant une vérification P08 avant toute conclusion `EXPIRED`. | `PaymentProperties.Expiration` + scheduler dédié. |
| 9 | **Rapprochement prestataires (P03/P08)** | Support dual : interrogation API (`checkStatus` / `verify_by_reference` / `listTransactions` / `listSettlements` sur Flutterwave, cf. [ADR 0005](0005-flutterwave-v3-provider-integration.md)) **et** import d'extrait/fichier normalisé JSON/CSV. | Port `PaymentProviderGateway` + adaptateur d'import batch/fichier P08. |
| 10 | **Reçu technique (P04/P05)** | Endpoint JSON de reçu technique (`GET /transactions/{id}/receipt`, `GET /manual-payments/{id}/receipt`) exposant uniquement les données de paiement (références, montant, devise, statut, date), sans PDF ni mention commerciale. | Projection de lecture dédiée (pas d'entité supplémentaire). |
| 11 | **Annulation (P01/P04/P05)** | `PaymentRequest` annulable si aucune transaction `PENDING`/`SUCCEEDED` ; `PaymentTransaction` annulable uniquement depuis `PENDING` (jamais après `SUCCEEDED`) ; `ManualPayment` annulable avec motif + auteur + `PaymentRecordCancelled` tant qu'aucun remboursement confirmé n'existe. | Règles explicites dans chaque agrégat. |

## Conventions techniques associées

| # | Sujet | Décision |
|---|---|---|
| **A** | **Claim JWT `applicationId` & isolation (P09)** | Extraction exclusive depuis le JWT authentifié (claim `application_id`, fallback `azp` puis `client_id`) via un port `ClientApplicationContext`. Tout accès inter-applications est filtré en base et retourne `404 Not Found` (anti-énumération). |
| **B** | **Packages des adapters** | Conserver la convention du socle existant (`adapter/rest/inbound`, `adapter/persistence/jpa/outbound`, `adapter/inbound/messaging`, `adapter/outbound/messaging`) et ajouter `adapter/outbound/provider/<provider>` pour les connecteurs P03. |

## Conséquences

- Chaque incrément T1 à T9 peut s'appuyer sur une base cohérente, testable et réversible par configuration.
- Si le métier arbitre différemment l'un des points 1–11 avant la livraison de la tâche correspondante, mettre à jour cet ADR (ou créer un ADR successeur) **avant** de figer le contrat OpenAPI concerné.
