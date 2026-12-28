@e2e
Feature: P03 Payment providers and available payment methods

  Scenario: Client discovers only active operational payment methods without secret exposure
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:method:read'
    When I call GET '/payment-methods?currency=XAF'
    Then The last request succeeded with the http status 'OK'
    And The available payment methods contain 'CARD,MTN_MOMO,ORANGE_MONEY' for provider 'FLUTTERWAVE' without secret fields
    And The available payment methods do not contain provider 'SIMULATED_BANK'

  Scenario: Admin registers a provider idempotently and rejects duplicates or raw secrets
    Given I am connected as user id 'ADMIN-1' with the scopes 'payment:admin:provider:write,payment:admin:provider:read'
    When I call POST '/admin/providers' with idempotency key 'idem-sim-reg-1' and body '{"code":"SIMULATED","name":"Simulated Sandbox","providerType":"SIMULATOR","environment":"SANDBOX","baseUrl":"http://localhost:19998","configurationReference":"env:SIMULATED","authMechanism":"BEARER_SECRET_KEY","supportedMethods":["BANK_TRANSFER"],"supportedCurrencies":["XAF"],"active":true,"supportsRefund":true,"supportsStatusCheck":true,"supportsSubaccountSplit":false}'
    Then The last request succeeded with the http status 'CREATED'
    When I call POST '/admin/providers' with idempotency key 'idem-sim-reg-1' and body '{"code":"SIMULATED","name":"Simulated Sandbox","providerType":"SIMULATOR","environment":"SANDBOX","baseUrl":"http://localhost:19998","configurationReference":"env:SIMULATED","authMechanism":"BEARER_SECRET_KEY","supportedMethods":["BANK_TRANSFER"],"supportedCurrencies":["XAF"],"active":true,"supportsRefund":true,"supportsStatusCheck":true,"supportsSubaccountSplit":false}'
    Then The last request succeeded with the http status 'CREATED'
    And The replayed provider id matches the last registered provider id and only 1 active row exists for code 'SIMULATED'
    When I call POST '/admin/providers' with idempotency key 'idem-sim-reg-1' and body '{"code":"SIMULATED","name":"Altered Name","providerType":"SIMULATOR","environment":"SANDBOX","baseUrl":"http://localhost:19998","configurationReference":"env:SIMULATED","authMechanism":"BEARER_SECRET_KEY","supportedMethods":["BANK_TRANSFER"],"supportedCurrencies":["XAF"],"active":true,"supportsRefund":true,"supportsStatusCheck":true,"supportsSubaccountSplit":false}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-001'
    When I call POST '/admin/providers' with idempotency key 'idem-sim-reg-2' and body '{"code":"SIMULATED","name":"Duplicate Sandbox","providerType":"SIMULATOR","environment":"SANDBOX","baseUrl":"http://localhost:19998","configurationReference":"env:SIMULATED","authMechanism":"BEARER_SECRET_KEY","supportedMethods":["BANK_TRANSFER"],"supportedCurrencies":["XAF"],"active":true,"supportsRefund":true,"supportsStatusCheck":true,"supportsSubaccountSplit":false}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-003'
    When I call POST '/admin/providers' with idempotency key 'idem-sim-bad-secret' and body '{"code":"SIMULATED","name":"Bad Secret","providerType":"SIMULATOR","environment":"SANDBOX","baseUrl":"http://localhost:19998","configurationReference":"FLWSECK_TEST-rawsecret","authMechanism":"BEARER_SECRET_KEY","supportedMethods":["CARD"],"supportedCurrencies":["XAF"],"active":true,"supportsRefund":true,"supportsStatusCheck":true,"supportsSubaccountSplit":false}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-002'

  Scenario: Deactivating a provider hides its methods and logs an audit entry
    Given I am connected as user id 'ADMIN-1' with the scopes 'payment:admin:provider:write,payment:method:read'
    When I call PATCH '/admin/providers/c1111111-1111-4111-8111-111111111111/activation' with body '{"active":false,"reason":"planned maintenance"}'
    Then The last request succeeded with the http status 'OK'
    And An audit log entry exists for entity type 'PAYMENT_PROVIDER' and action 'PROVIDER_DEACTIVATED'
    When I call GET '/payment-methods?currency=XAF'
    Then The last request succeeded with the http status 'OK'
    And The available payment methods do not contain provider 'FLUTTERWAVE'
    When I call PATCH '/admin/providers/c1111111-1111-4111-8111-111111111111/activation' with body '{"active":true,"reason":"maintenance finished"}'
    Then The last request succeeded with the http status 'OK'

  Scenario: Provider admin endpoints enforce authentication and scopes
    Given I am not authenticated
    When I call GET '/admin/providers'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:method:read'
    When I call GET '/admin/providers'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
