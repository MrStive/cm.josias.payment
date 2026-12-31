@e2e
Feature: P01 Payment requests lifecycle, isolation and idempotency

  Scenario: Create, replay idempotently, reject conflicts, cancel and re-create with same externalReference
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:request:read'
    When I call POST '/payment-requests' with idempotency key 'idem-pr-1' and body '{"amount":100000,"currency":"XAF","payerReference":"USER-458","externalReference":"OP-2026-E2E-1","sourceSystem":"APP-ALPHA","description":"Opaque ref","preferredMethod":"ORANGE_MONEY","returnUrl":"https://client.example.cm/return"}'
    Then The last request succeeded with the http status 'CREATED'
    And I remember the created payment request id
    And The payment request response has status 'OPEN' and applicationId 'APP-ALPHA'
    When I call POST '/payment-requests' with idempotency key 'idem-pr-1' and body '{"amount":100000,"currency":"XAF","payerReference":"USER-458","externalReference":"OP-2026-E2E-1","sourceSystem":"APP-ALPHA","description":"Opaque ref","preferredMethod":"ORANGE_MONEY","returnUrl":"https://client.example.cm/return"}'
    Then The last request succeeded with the http status 'CREATED'
    And The replayed payment request id matches the remembered id
    When I call POST '/payment-requests' with idempotency key 'idem-pr-1' and body '{"amount":99999,"currency":"XAF","payerReference":"USER-458","externalReference":"OP-2026-E2E-1","sourceSystem":"APP-ALPHA"}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-001'
    When I call POST '/payment-requests' with idempotency key 'idem-pr-dup' and body '{"amount":100000,"currency":"XAF","payerReference":"USER-458","externalReference":"OP-2026-E2E-1"}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-005'
    When I cancel the last created payment request with idempotency key 'idem-pr-cancel-1' and body '{"reason":"caller cancelled","requestedBy":"USER-101"}'
    Then The last request succeeded with the http status 'OK'
    And The payment request response has status 'CANCELLED' and applicationId 'APP-ALPHA'
    And After max 60 seconds, a 'PaymentCancelled' event is emitted on 'payment.domain.events' for payment request 'LAST'
    And After max 10 seconds, the outbox table has no pending rows for payment request 'LAST'
    When I fetch the last created payment request history
    Then The last request succeeded with the http status 'OK'
    And The payment request history contains transitions 'OPEN,CANCELLED'
    When I call POST '/payment-requests' with idempotency key 'idem-pr-recreate' and body '{"amount":100000,"currency":"XAF","payerReference":"USER-458","externalReference":"OP-2026-E2E-1"}'
    Then The last request succeeded with the http status 'CREATED'
    And The payment request response has status 'OPEN' and applicationId 'APP-ALPHA'

  Scenario: Reject invalid amount, unsupported currency and past expiresAt
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write'
    When I call POST '/payment-requests' with idempotency key 'idem-bad-zero' and body '{"amount":0,"currency":"XAF","payerReference":"USER-1","externalReference":"EXT-BAD-0"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-005'
    When I call POST '/payment-requests' with idempotency key 'idem-bad-curr' and body '{"amount":5000,"currency":"USD","payerReference":"USER-1","externalReference":"EXT-BAD-USD"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-004'
    When I call POST '/payment-requests' with idempotency key 'idem-bad-exp' and body '{"amount":5000,"currency":"XAF","payerReference":"USER-1","externalReference":"EXT-BAD-EXP","expiresAt":"2020-01-01T00:00:00Z"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-002'

  Scenario: Admin expiration sweep expires overdue request and blocks subsequent cancellation
    Given I am connected as user id 'ADMIN-1' with the scopes 'payment:admin:request:write'
    When I call POST '/admin/payment-requests/expire' with body '{}'
    Then The last request succeeded with the http status 'OK'
    And After max 60 seconds, a 'PaymentExpired' event is emitted on 'payment.domain.events' for payment request 'd3333333-3333-4333-8333-333333333333'
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write'
    When I call POST '/payment-requests/d3333333-3333-4333-8333-333333333333/cancel' with idempotency key 'idem-cancel-exp' and body '{"reason":"too late"}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-004'

  Scenario: Multi-application isolation and authorization are enforced
    Given I am not authenticated
    When I call GET '/payment-requests'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:method:read'
    When I call GET '/payment-requests'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:read'
    When I call GET '/payment-requests/d2222222-2222-4222-8222-222222222222'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-004'
    When I call GET '/payment-requests/d1111111-1111-4111-8111-111111111111'
    Then The last request succeeded with the http status 'OK'
    And The payment request response has status 'OPEN' and applicationId 'APP-ALPHA'
