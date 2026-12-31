@e2e
Feature: P06 Provider webhooks, authentication, deduplication, quarantine and replay

  Scenario: Authenticated webhook verifies server-side, confirms transaction, ignores duplicate and rejects late failure
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write,payment:transaction:read'
    When I create a payment request with idempotency key 'idem-wh-req-1' and body '{"amount":40000,"currency":"XAF","payerReference":"USER-WH-1","externalReference":"EXT-WH-1"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-wh-tx-1' and body '{"paymentMethod":"ORANGE_MONEY","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237690000001","payerName":"SUCCEED_ON_VERIFY"}'
    Then The last request succeeded with the http status 'CREATED'
    And The transaction response has status 'PENDING' and uncertain 'false'
    When I send an authenticated TEST_GATEWAY webhook for the remembered transaction with eventId 'evt-wh-ok-1', status 'successful' and amount 40000 'XAF'
    Then The last request succeeded with the http status 'OK'
    And The webhook ack has status 'PROCESSED'
    And The remembered transaction has status 'SUCCEEDED' in database
    And The remembered transaction status history records the remembered notification reference
    And After max 60 seconds, a 'PaymentSucceeded' event is emitted on 'payment.domain.events' for the remembered transaction
    And No secret header value 'test-only-tg-hash' is stored in t_payment_notification
    When I send an authenticated TEST_GATEWAY webhook for the remembered transaction with eventId 'evt-wh-ok-1', status 'successful' and amount 40000 'XAF'
    Then The last request succeeded with the http status 'OK'
    And The webhook ack has status 'DUPLICATE'
    When I send an authenticated TEST_GATEWAY webhook for the remembered transaction with eventId 'evt-wh-late-fail-1', status 'failed' and amount 40000 'XAF'
    Then The last request succeeded with the http status 'OK'
    And The webhook ack has status 'QUARANTINED'
    And The remembered transaction has status 'SUCCEEDED' in database

  Scenario: Unauthenticated webhooks return 401 and never alter transactions or store secrets
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write'
    When I create a payment request with idempotency key 'idem-wh-req-unauth' and body '{"amount":15000,"currency":"XAF","payerReference":"USER-WH-2","externalReference":"EXT-WH-UNAUTH"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-wh-tx-unauth' and body '{"paymentMethod":"MTN_MOMO","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237670000002","payerName":"STAY_PENDING"}'
    Then The last request succeeded with the http status 'CREATED'
    When I send an unauthenticated webhook to '/webhooks/TEST_GATEWAY' with header 'x-test-webhook-secret' value 'wrong-secret' and body '{"event":"charge.completed","data":{"eventId":"evt-bad","status":"successful"}}'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code 'PAYMENT-401-001'
    And The remembered transaction has status 'PENDING' in database
    And No secret header value 'wrong-secret' is stored in t_payment_notification
    When I send an unauthenticated webhook to '/webhooks/flutterwave' with header '' value '' and body '{"event":"charge.completed","data":{"id":123}}'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code 'PAYMENT-401-001'
    When I send an unauthenticated webhook to '/webhooks/flutterwave' with header 'verif-hash' value 'invalid-hash' and body '{"event":"charge.completed","data":{"id":123}}'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code 'PAYMENT-401-001'
    And No secret header value 'invalid-hash' is stored in t_payment_notification

  Scenario: Amount mismatch and unknown reference are quarantined and protected by admin scope
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write'
    When I create a payment request with idempotency key 'idem-wh-req-mis' and body '{"amount":30000,"currency":"XAF","payerReference":"USER-WH-3","externalReference":"EXT-WH-MIS"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-wh-tx-mis' and body '{"paymentMethod":"ORANGE_MONEY","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237690000003","payerName":"SUCCEED_ON_VERIFY"}'
    Then The last request succeeded with the http status 'CREATED'
    When I send an authenticated TEST_GATEWAY webhook for the remembered transaction with eventId 'evt-wh-mis-1', status 'successful' and amount 9999 'XAF'
    Then The last request succeeded with the http status 'OK'
    And The webhook ack has status 'QUARANTINED'
    And The remembered transaction has status 'PENDING' in database
    When I send an authenticated TEST_GATEWAY webhook with eventId 'evt-wh-unknown-1', providerTxId 'TG-UNKNOWN', txRef 'PAY-UNKNOWN', status 'successful' and amount 10000 'XAF'
    Then The last request succeeded with the http status 'OK'
    And The webhook ack has status 'QUARANTINED'
    When I call GET '/admin/notifications?status=QUARANTINED'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'ADMIN-1' with the scopes 'payment:admin:notification:read'
    When I call GET '/admin/notifications?status=QUARANTINED'
    Then The last request succeeded with the http status 'OK'
    And The notifications list contains the remembered notification

  Scenario: Transient verify failure stores FAILED notification and admin replay resolves transaction
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:write,payment:transaction:write,payment:admin:notification:read,payment:admin:notification:write'
    When I create a payment request with idempotency key 'idem-wh-req-rpl' and body '{"amount":22000,"currency":"XAF","payerReference":"USER-WH-4","externalReference":"EXT-WH-RPL"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-wh-tx-rpl' and body '{"paymentMethod":"MTN_MOMO","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237670000004","payerName":"FAIL_VERIFY_ONCE"}'
    Then The last request succeeded with the http status 'CREATED'
    When I send an authenticated TEST_GATEWAY webhook for the remembered transaction with eventId 'evt-wh-rpl-1', status 'successful' and amount 22000 'XAF'
    Then The last request succeeded with the http status 'OK'
    And The webhook ack has status 'FAILED'
    And The remembered transaction has status 'PENDING' in database
    When I replay the remembered notification as admin
    Then The last request succeeded with the http status 'OK'
    And The notification response has status 'PROCESSED'
    And The remembered transaction has status 'SUCCEEDED' in database
    And After max 60 seconds, a 'PaymentSucceeded' event is emitted on 'payment.domain.events' for the remembered transaction
