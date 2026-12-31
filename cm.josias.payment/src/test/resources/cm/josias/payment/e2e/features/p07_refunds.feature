@e2e
Feature: P07 Electronic and manual refunds, total and partial, balance cap and isolation

  Scenario: Scenario G - Total electronic refund succeeds and blocks subsequent refund
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write,payment:transaction:verify,payment:refund:write,payment:refund:read'
    When I create a payment request with idempotency key 'idem-rfd-req-g' and body '{"amount":60000,"currency":"XAF","payerReference":"USER-G","externalReference":"EXT-RFD-G"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-rfd-tx-g' and body '{"paymentMethod":"ORANGE_MONEY","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237690000010","payerName":"SUCCEED_ON_VERIFY"}'
    Then The last request succeeded with the http status 'CREATED'
    When I verify the remembered transaction
    Then The last request succeeded with the http status 'OK'
    When I initiate an electronic refund for the remembered transaction with idempotency key 'idem-rfd-full-1', amount 60000, currency 'XAF' and reason 'total refund'
    Then The last request succeeded with the http status 'CREATED'
    And The refund response has status 'PENDING'
    When I confirm the remembered refund with idempotency key 'idem-rfd-confirm-g'
    Then The last request succeeded with the http status 'OK'
    And The refund response has status 'SUCCEEDED'
    And After max 60 seconds, a 'RefundSucceeded' event is emitted on 'payment.domain.events' for the remembered refund
    When I initiate an electronic refund for the remembered transaction with idempotency key 'idem-rfd-full-2', amount 100, currency 'XAF' and reason 'already refunded'
    Then The last request failed with the http status 'UNPROCESSABLE_CONTENT' and error code 'PAYMENT-422-004'
    Given I am connected as application 'APP-BETA' and user id 'USER-202' with the scopes 'payment:refund:read'
    When I fetch the remembered refund as another application
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-008'

  Scenario: Scenario H - Partial refunds enforce cumulative cap and failed refund releases balance
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write,payment:transaction:verify,payment:refund:write,payment:refund:read'
    When I create a payment request with idempotency key 'idem-rfd-req-h' and body '{"amount":100000,"currency":"XAF","payerReference":"USER-H","externalReference":"EXT-RFD-H"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-rfd-tx-h' and body '{"paymentMethod":"MTN_MOMO","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237670000010","payerName":"SUCCEED_ON_VERIFY"}'
    Then The last request succeeded with the http status 'CREATED'
    When I verify the remembered transaction
    Then The last request succeeded with the http status 'OK'
    When I initiate an electronic refund for the remembered transaction with idempotency key 'idem-rfd-p1', amount 30000, currency 'XAF' and reason 'partial 1'
    Then The last request succeeded with the http status 'CREATED'
    When I confirm the remembered refund with idempotency key 'idem-rfd-p1-c'
    Then The last request succeeded with the http status 'OK'
    When I initiate an electronic refund for the remembered transaction with idempotency key 'idem-rfd-p-fail', amount 40000, currency 'XAF' and reason 'will fail'
    Then The last request succeeded with the http status 'CREATED'
    When I fail the remembered refund with idempotency key 'idem-rfd-p-fail-x' and reason 'bank rejected'
    Then The last request succeeded with the http status 'OK'
    And The refund response has status 'FAILED'
    And After max 60 seconds, a 'RefundFailed' event is emitted on 'payment.domain.events' for the remembered refund
    When I initiate an electronic refund for the remembered transaction with idempotency key 'idem-rfd-p2', amount 70000, currency 'XAF' and reason 'remaining 70000'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate an electronic refund for the remembered transaction with idempotency key 'idem-rfd-p3', amount 1, currency 'XAF' and reason 'exceeds cap'
    Then The last request failed with the http status 'UNPROCESSABLE_CONTENT' and error code 'PAYMENT-422-004'

  Scenario: Manual external refund attaches evidence and blocks manual payment cancellation
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:manual:write,payment:manual:read,payment:refund:write,payment:refund:read'
    When I record a manual payment with idempotency key 'idem-rfd-mp-1' and body '{"amount":50000,"currency":"XAF","paymentMethod":"CASH","payerReference":"USER-M","externalReference":"EXT-RFD-MP","recordedBy":"ADMIN-1","receivedAt":"2026-12-23T10:30:00+01:00"}'
    Then The last request succeeded with the http status 'CREATED'
    When I record a manual refund for the remembered manual payment with idempotency key 'idem-rfd-mp-r1', amount 15000, currency 'XAF', method 'CASH', confirmed 'true' and evidence 's3://proofs/cash-return-1.pdf'
    Then The last request succeeded with the http status 'CREATED'
    And The refund response has status 'SUCCEEDED'
    And After max 60 seconds, a 'RefundSucceeded' event is emitted on 'payment.domain.events' for the remembered refund
    When I fetch the remembered refund evidences
    Then The last request succeeded with the http status 'OK'
    And The evidences list has size 1
    When I cancel the remembered manual payment with idempotency key 'idem-rfd-mp-cancel' and body '{"cancelledBy":"ADMIN-1","reason":"must be blocked"}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-008'

  Scenario: Refund endpoints enforce authentication and scopes
    Given I am not authenticated
    When I call GET '/refunds'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:manual:read'
    When I call GET '/refunds'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
