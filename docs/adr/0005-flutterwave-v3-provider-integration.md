# ADR 0005 — Intégration du prestataire Flutterwave API v3 (Profil CM / XAF)

- **Statut** : Accepté
- **Date** : 2026-12-28
- **Contrat de référence** : `cm.josias.payment/specs/openapi/outbound/flutterwave-v3.yaml` (OpenAPI 3.0.3)

## Contexte

Le microservice **Payment** doit s'appuyer sur **Flutterwave API v3** comme agrégateur principal pour encaisser (Orange Money CM, MTN MoMo CM, cartes Visa/Mastercard via page hébergée), vérifier les transactions, effectuer des remboursements, gérer éventuellement des sous-comptes marchands (split payment), et rapprocher les opérations/règlements.

Payment devant rester **générique, indépendant et multi-applications**, aucun concept client (`invoice`, `lease`, `landlord`, `tenant`, `agency`) ne doit fuiter dans le cœur métier.

## Décision

Intégrer Flutterwave strictement comme un **adaptateur indépendant** sous `adapter/outbound/provider/flutterwave/` derrière les ports communs de P03 (`PaymentProviderGateway`).

| Fonctionnalité Payment | Mapping Flutterwave API v3 | Notes & garde-fous |
|---|---|---|
| **P03 — Prestataire & secrets** | Code prestataire `FLUTTERWAVE` ; base URL `https://api.flutterwave.com` | Secrets `FLUTTERWAVE_SECRET_KEY` et `FLUTTERWAVE_WEBHOOK_SECRET_HASH` exclusivement externalisés (jamais en base, API ou logs). |
| **P03 — Sous-comptes / split** | `POST/GET/PUT/DELETE /v3/subaccounts`, champ `subaccounts[]` | Modélisé comme une capacité générique de **ventilation vers sous-compte marchand** (`subaccountId` + règle de split), sans notion de bailleur/agence. |
| **P02 — Mobile Money direct** | `POST /v3/charges?type=mobile_money_franco` (`country=CM`, `currency=XAF`) | `ORANGE_MONEY` → `network=ORANGEMONEY`, `MTN_MOMO` → `network=MTN`. `tx_ref = internalReference`. Bornes configurables (CM : `100` à `2 800 000` XAF). |
| **P02 — Carte / Checkout hébergé** | `POST /v3/payments` (`payment_options: "mobilemoneyfranc,card"`) | Retourne `data.link` (`redirectUrl`). **Zéro donnée de carte** stockée dans Payment. |
| **Contact payeur technique** | `email` (requis par Flutterwave), `phone_number` (requis MoMo), `fullname` (optionnel) | Transmis comme paramètres techniques du canal de paiement lors de l'initiation — jamais comme un profil utilisateur métier. |
| **P06 — Webhooks signés** | `POST /webhooks/flutterwave` (chaîne de sécurité dédiée sans JWT client) | Comparaison à temps constant (`MessageDigest.isEqual`) de `verif-hash` contre `FLUTTERWAVE_WEBHOOK_SECRET_HASH` (`401` sinon). Persistance brute dans `t_payment_notification`, déduplication par `data.id`, acquittement `< 60s`. |
| **P06 — Vérification serveur obligatoire** | `GET /v3/transactions/{id}/verify` | **Obligatoire** avant de passer en `SUCCEEDED` et publier `PaymentSucceeded`. Contrôler `data.status == "successful"`, `data.amount`, `data.currency`, `data.tx_ref`. |
| **P07 — Remboursements** | `POST /v3/transactions/{id}/refund` | Remboursement total (`amount` omis) ou partiel (`amount` renseigné) ; suivi séparé du paiement initial. |
| **P07 — Transferts sortants (optionnel)** | `POST /v3/transfers`, `POST /v3/bulk-transfers`, `GET /v3/banks/{country}`, `POST /v3/accounts/resolve`, `GET /v3/transfers/rates` | Isolé derrière un port de décaissement dédié si activé ultérieurement (idempotence par `reference`). |
| **P08 — Vérification individuelle** | `GET /v3/transactions/{id}/verify` **et** `GET /v3/transactions/verify_by_reference?tx_ref=...` | `verify_by_reference` est indispensable pour lever les doutes après un timeout d'initialisation (lorsque `data.id` n'a pas été reçu). |
| **P08 — Rapprochement global J+1** | `GET /v3/transactions`, `GET /v3/settlements`, `GET /v3/balances` | Complété par l'import JSON/CSV normalisé. |
| **Frais prestataire** | `TransactionData.app_fee` / `merchant_fee` | Alimente `providerFeeAmount` (cf. ADR 0004 #4) sans calcul tarifaire métier. |

## Conséquences

- En tâche **T2 (P03)**, la génération OpenAPI client Flutterwave (si activée) utilisera un répertoire dédié `build/generated/sources/openapi/flutterwave` et un package `cm.josias.generated.payment.adapter.outbound.provider.flutterwave`, sans jamais polluer `main`, `domain-events` ni `inbound-events`.
- Les tests E2E et d'intégration de `FlutterwaveProviderAdapter` utiliseront un simulateur HTTP déterministe (WireMock) sans dépendre de la sandbox externe.
- Toute réponse d'initialisation (`ChargeResponse` ou `StandardPaymentResponse`) laisse la transaction en `PENDING` jusqu'à vérification serveur via `/verify`.
