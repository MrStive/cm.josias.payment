@e2e
Feature: P08 Pending verification, global reconciliation and traced anomaly management

  Scenario: Import statement detects discrepancies without mutating transaction and anomaly can be resolved
    Given I am connected as application 'APP-ALPHA' and user id 'ADMIN-1' with the scopes 'payment:request:write,payment:transaction:write,payment:admin:reconciliation:read,payment:admin:reconciliation:write'
    When I create a payment request with idempotency key 'idem-rec-req-1' and body '{"amount":25000,"currency":"XAF","payerReference":"USER-REC-1","externalReference":"EXT-REC-1"}'
    Then The last request succeeded with the http status 'CREATED'
    When I initiate a transaction for the remembered payment request with idempotency key 'idem-rec-tx-1' and body '{"paymentMethod":"ORANGE_MONEY","providerCode":"TEST_GATEWAY","payerPhoneNumber":"237690000088","payerName":"STAY_PENDING"}'
    Then The last request succeeded with the http status 'CREATED'
    When I import a reconciliation statement for the remembered transaction with discrepancy entries
    Then The last request succeeded with the http status 'OK'
    And The reconciliation summary reports at least 5 anomalies
    And The remembered transaction has status 'PENDING' in database
    When I call GET '/admin/reconciliation/anomalies?providerCode=TEST_GATEWAY&size=100'
    Then The last request succeeded with the http status 'OK'
    And The anomalies list contains types 'AMOUNT_MISMATCH,PENDING_IN_PAYMENT_SUCCEEDED_AT_PROVIDER,DUPLICATE_PROVIDER_RECORD,MISSING_IN_PAYMENT,UNKNOWN_REFERENCE'
    When I resolve the remembered anomaly with action 'RESOLVED', actor 'ADMIN-REC' and notes 'checked against bank statement'
    Then The last request succeeded with the http status 'OK'
    And The anomaly response has resolutionStatus 'RESOLVED'

  Scenario: Run provider API reconciliation and verify pending batch
    Given I am connected as application 'APP-ALPHA' and user id 'ADMIN-1' with the scopes 'payment:admin:reconciliation:write'
    When I run provider API reconciliation for 'TEST_GATEWAY'
    Then The last request succeeded with the http status 'OK'
    And The reconciliation summary reports at least 0 anomalies
    When I trigger pending transaction verification with limit 20
    Then The last request succeeded with the http status 'OK'
    And The pending verification summary reports checkedCount at least 0

  Scenario: Reconciliation admin endpoints enforce authentication and scopes
    Given I am not authenticated
    When I call GET '/admin/reconciliation/anomalies'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:transaction:read'
    When I call GET '/admin/reconciliation/anomalies'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
