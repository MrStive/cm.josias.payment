---
name: payment-security-performance
description: Secure and keep efficient cm.josias.payment authentication, JWT applicationId isolation, provider webhook verification, PCI/secret hygiene, idempotency, audit, resilience, and persistence performance.
---

# Security, performance, and resilience

Apply when changing security, API exposure, multi-application access, webhooks, provider connectors, persistence queries, event processing, concurrency, or runtime resources. Detailed rules: `.ai/guidelines.md` **§6, §7, §8**.

## Security & isolation

- Stateless OAuth2 JWT resource server (RS256, issuer + audience + external public key) with deny-by-default (`anyRequest().denyAll()`). Only `/actuator/health`, `/actuator/health/**`, and `/actuator/info` are public (`show-details: never`).
- Declare narrowest scopes in `config/Scopes.java` and match exact HTTP method + path in `config/SecurityConfig.java`.
- Derive `applicationId` **exclusively** from the authenticated JWT security context (never from a request body field). Apply `applicationId` as a mandatory predicate **in the database query** for every read and write; map cross-application access to `404 Not Found` (anti-enumeration, per ADR 0004).
- Separate security filter chain for provider webhooks (`/callbacks/providers/{providerCode}`): authenticate strictly via the provider's signature/HMAC mechanism inside `PaymentProviderGateway`; reject unauthenticated or replayed callbacks.
- **PCI & secrets**: never store card PAN/CVV/sensitive cardholder data (use provider hosted pages/components). Never commit real credentials or private keys outside `src/test/resources/`. Never store cleartext provider secrets in DB, API responses, error payloads, or logs.
- CSRF is disabled only for the stateless bearer-token API; reassess if cookie/session auth is ever introduced.
- Explicitly map request fields (no mass assignment) and return stable `ApiError` responses without SQL, stack traces, or internal topology. Propagate `X-Correlation-Id` via `CorrelationIdFilter` and never log bearer tokens, secrets, or unnecessary personal/financial data.
- Write immutable `PaymentAuditLog` records for every sensitive operation (never modifiable by client applications).

## Idempotency, resilience & performance

- Enforce persistent idempotency keyed by `(applicationId, operation, idempotencyKey)` with request payload hash (same payload replays stored outcome; mismatched payload returns conflict) and DB unique constraint as final guard.
- Keep DB transactions short; **never** make remote HTTP calls to payment providers inside a DB transaction.
- Configure per-provider timeouts, bounded retries with backoff, and isolated circuit breakers so one failing provider cannot degrade others. Never turn a timeout into a confirmed failure or success.
- Bound all collection reads with `PageSpec` (max `100`) and deterministic ordering; avoid N+1 queries by using JPQL projections. Check query count and SQL shape before adding indexes, caching, or parallelism.
- Outbox/inbox processing must use bounded claims/batches (`FOR UPDATE SKIP LOCKED`), retry/backoff, and quarantine/dead-letter rather than unbounded polling or hot loops.
- Handle asynchronous provider flows without blocking servlet threads waiting for user payment confirmation.

## Verification

- For every changed/new protected route, cover: unauthenticated (401), invalid JWT (401), insufficient scope (403), cross-application access (404), and authorized request (2xx).
- Report concrete workload and measurements before claiming any performance improvement.
