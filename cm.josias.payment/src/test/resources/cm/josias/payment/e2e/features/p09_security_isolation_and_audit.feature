@e2e
Feature: P09 Multi-application isolation and immutable audit logs

  Scenario: Application sees only its own audit logs and can fetch them by id
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:audit:read'
    When I call GET '/audit-logs?size=100'
    Then The last request succeeded with the http status 'OK'
    And The audit log list contains at least entries with ids 'b1111111-1111-4111-8111-111111111111,b2222222-2222-4222-8222-222222222222'
    And The audit log list contains only entries for application 'APP-ALPHA'
    When I call GET '/audit-logs/b1111111-1111-4111-8111-111111111111'
    Then The last request succeeded with the http status 'OK'
    And The audit log response has id 'b1111111-1111-4111-8111-111111111111' and applicationId 'APP-ALPHA'

  Scenario: Cross-application audit log access returns not found
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:audit:read'
    When I call GET '/audit-logs/b3333333-3333-4333-8333-333333333333'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-002'

  Scenario: Missing application identity claim in JWT is rejected
    Given I am connected as user id 'USER-NO-APP' with the scopes 'payment:audit:read'
    When I call GET '/audit-logs?size=100'
    Then The last request failed with the http status 'FORBIDDEN' and error code 'PAYMENT-403-001'

  Scenario: Fallback azp claim identifies the authenticated application
    Given I am connected via azp as application 'APP-BETA' and user id 'USER-202' with the scopes 'payment:audit:read'
    When I call GET '/audit-logs?size=100'
    Then The last request succeeded with the http status 'OK'
    And The audit log list contains 1 entries with ids 'b3333333-3333-4333-8333-333333333333'

  Scenario: Admin audit endpoint supports cross-application inspection and enforces scope
    Given I am not authenticated
    When I call GET '/admin/audit-logs'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:audit:read'
    When I call GET '/admin/audit-logs'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ADMIN-1' with the scopes 'payment:admin:audit:read'
    When I call GET '/admin/audit-logs?size=100'
    Then The last request succeeded with the http status 'OK'
    And The audit log list contains at least entries with ids 'b1111111-1111-4111-8111-111111111111,b2222222-2222-4222-8222-222222222222,b3333333-3333-4333-8333-333333333333'
    When I call GET '/admin/audit-logs?applicationId=APP-BETA'
    Then The last request succeeded with the http status 'OK'
    And The audit log list contains 1 entries with ids 'b3333333-3333-4333-8333-333333333333'

  Scenario: Audit logs are immutable and cannot be modified or deleted via API
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:audit:read,payment:admin:audit:read'
    When I call DELETE '/audit-logs/b1111111-1111-4111-8111-111111111111'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    When I call PUT '/audit-logs/b1111111-1111-4111-8111-111111111111' with raw body '{"action":"TAMPERED"}'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
