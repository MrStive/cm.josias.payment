---
name: payment-domain
description: Add or change generic multi-application Payment business rules (P01–P09), value objects, state machines, invariants, and §17 ADR decisions in cm.josias.payment.
---

# Payment domain work

Apply when defining or changing Payment concepts, lifecycle rules, validations, or use cases. Reference: `cm.josias.payment/specs/openapi/documentation.txt` (v2.0), `.ai/guidelines.md` **§2, §4**, and `docs/adr/0004-payment-business-decisions.md`.

## Independence & scope boundaries

- Payment processes money and payment operations only; client applications own business meaning.
- Never introduce client domain concepts: profiles, business roles, customers, products, orders, invoices, subscriptions, leases, contracts, debts, commercial balances, or client tariffs.
- Keep `externalReference`, `payerReference`, `recordedBy`, `requestedBy`, `sourceSystem`, and `description` strictly opaque (store and return verbatim without interpreting or transforming).
- The current `Demo` aggregate is a temporary technical smoke scaffold (`docs/adr/0003-demo-smoke-slice.md`). Never extrapolate Payment policy from it.

## Non-negotiable invariants & state machines

- Model identifiers and validated value objects explicitly (`ApplicationId`, `Money`, `CurrencyCode`, `OpaqueReference`); reject zero/negative amounts and unsupported currencies in the domain.
- **No false confirmation**: creating a `PaymentRequest` (P01), recording a `ManualPayment` (P05), receiving an initialization response, or hitting a timeout/missing callback **never** proves funds were received or transferred. Verify uncertain `PENDING` transactions (P08) before retrying or concluding.
- **Transaction lifecycle (P04 §6.2–6.3)**: `INITIATED -> {PENDING, SUCCEEDED (only if reliably confirmed), FAILED}`; `PENDING -> {SUCCEEDED, FAILED, CANCELLED, EXPIRED}`. Reject all other transitions with stable `PAYMENT-<http>-<seq>` domain errors. **`SUCCEEDED` must never transition to `FAILED`**.
- **State history**: every transition records previous status, new status, timestamp, origin, notification reference, reason, and actor.
- **Manual payments (P05 §7.6–7.8)**: statuses `RECORDED`, `PENDING_VALIDATION`, `VALIDATED`, `REJECTED`, `CANCELLED`. Flag suspected duplicates (`potentialDuplicate`) without abusive automatic rejection of legitimate identical payments (only the idempotency key blocks technical replays). Never silently delete; corrections record before/after values, reason, author, timestamp, and publish `PaymentRecordCorrected`.
- **Notifications (P06)**: never confirm from an unauthenticated notification; verify provider, amount, currency, external reference, and state consistency.
- **Refunds (P07 §9.3)**: tracked separately from the initial payment; initial payment must be `SUCCEEDED` (or eligible manual payment per ADR 0004); amount > 0; cumulative refunds (confirmed + in-progress) never exceed the initial amount; clearly distinguish declarative manual refunds from provider-executed refunds.
- **Reconciliation (P08 §10.4)**: record anomalies with transaction, nature, detection date, source, resolution status, and actor; never auto-apply unverified financial mutations.

## Decisions before coding (§17)

- Before freezing any API contract or behavior covered by §17 (manual validation, correction vs compensating op, manual refund evidence, provider fees, fee bearer, supported currencies, partial payments, expiration windows, reconciliation sources, technical receipts, cancellations), check `docs/adr/0004-payment-business-decisions.md`.
- Do not silently invent or override a business decision. Isolate configurable policies behind explicit ports or typed `PaymentProperties`, and record new/changed arbitrations in a new ADR before implementing.
