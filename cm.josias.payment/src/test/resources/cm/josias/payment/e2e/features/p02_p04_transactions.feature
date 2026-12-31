@e2e
Feature: P02 and P04 Electronic payment transactions, two-phase lifecycle, history and receipt

  Scenario: Initiate Orange Money, verify succeeded, publish PaymentSucceeded, inspect receipt and reject cancel
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:request:read,payment:transaction:write,payment:transaction:read,payment:transaction:verify'
    When I create a payment request with idempotency key 'idem-tx-req-1' and body '{"amount":100000,"currency":"XAF","payerReference":"USER-458","externalReference":"EXT-TX-OM-1","sourceSystem":"APP-ALPHA"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-tx-init-1' and body '{"paymentMethod":"ORANGE_MONEY","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237690000000","payerEmail":"payer@example.cm","payerName":"SUCCEED_ON_VERIFY"}'
    Then The last request succeeded with the http status 'CREATED'
    And The transaction response has status 'PENDING' and uncertain 'false'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-tx-init-1' and body '{"paymentMethod":"ORANGE_MONEY","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237690000000","payerEmail":"payer@example.cm","payerName":"SUCCEED_ON_VERIFY"}'
    Then The last request succeeded with the http status 'CREATED'
    And The replayed transaction id matches the remembered transaction id
    When I verify the remembered transaction
    Then The last request succeeded with the http status 'OK'
    And The transaction response has status 'SUCCEEDED' and uncertain 'false'
    And After max 60 seconds, a 'PaymentSucceeded' event is emitted on 'payment.domain.events' for the remembered transaction
    When I fetch the remembered transaction receipt
    Then The last request succeeded with the http status 'OK'
    And The receipt response has status 'SUCCEEDED' and externalReference 'EXT-TX-OM-1'
    When I fetch the remembered transaction history
    Then The last request succeeded with the http status 'OK'
    And The transaction history contains transitions 'INITIATED,PENDING,SUCCEEDED'
    When I fetch the remembered payment request
    Then The last request succeeded with the http status 'OK'
    And The payment request has status 'COMPLETED' and 1 attempt(s)
    When I cancel the remembered transaction with idempotency key 'idem-tx-cancel-after-ok' and body '{"reason":"cannot cancel succeeded"}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-006'
    Given I am connected as application 'APP-BETA' and user id 'USER-202' with the scopes 'payment:transaction:read'
    When I fetch the remembered transaction as another application
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-005'

  Scenario: Timeout leaves transaction PENDING uncertain and subsequent verify resolves it
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write,payment:transaction:verify'
    When I create a payment request with idempotency key 'idem-tx-req-tmo' and body '{"amount":25000,"currency":"XAF","payerReference":"USER-458","externalReference":"EXT-TX-TMO-1"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-tx-init-tmo' and body '{"paymentMethod":"MTN_MOMO","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237670000000","payerName":"TIMEOUT_INIT"}'
    Then The last request succeeded with the http status 'CREATED'
    And The transaction response has status 'PENDING' and uncertain 'true'
    When I verify the remembered transaction
    Then The last request succeeded with the http status 'OK'
    And The transaction response has status 'SUCCEEDED' and uncertain 'false'

  Scenario: Synchronous failure reopens request and allows retry; Card returns hosted redirect and cancel works on PENDING
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:request:read,payment:transaction:write'
    When I create a payment request with idempotency key 'idem-tx-req-card' and body '{"amount":50000,"currency":"XAF","payerReference":"USER-458","externalReference":"EXT-TX-CARD-1"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-tx-init-fail' and body '{"paymentMethod":"CARD","providerCode":"TEST_GATEWAY","payerEmail":"payer@example.cm","payerName":"FAIL_INIT"}'
    Then The last request succeeded with the http status 'CREATED'
    And The transaction response has status 'FAILED' and uncertain 'false'
    And After max 60 seconds, a 'PaymentFailed' event is emitted on 'payment.domain.events' for the remembered transaction
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-tx-init-card' and body '{"paymentMethod":"CARD","providerCode":"TEST_GATEWAY","payerEmail":"payer@example.cm","payerName":"STAY_PENDING"}'
    Then The last request succeeded with the http status 'CREATED'
    And The transaction response has status 'PENDING' and uncertain 'false'
    And The transaction response has a redirectUrl starting with 'https://test-gateway.local/checkout/'
    When I cancel the remembered transaction with idempotency key 'idem-tx-cancel-pending' and body '{"reason":"user abandoned checkout"}'
    Then The last request succeeded with the http status 'OK'
    And The transaction response has status 'CANCELLED' and uncertain 'false'
    And After max 60 seconds, a 'PaymentCancelled' event is emitted on 'payment.domain.events' for the remembered transaction
    When I fetch the remembered payment request
    Then The last request succeeded with the http status 'OK'
    And The payment request has status 'OPEN' and 2 attempt(s)

  Scenario: Transaction endpoints enforce authentication and scopes
    Given I am not authenticated
    When I call GET '/transactions'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:read'
    When I call GET '/transactions'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
