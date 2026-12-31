@e2e
Feature: Security, JWT validation, and Actuator probes

  Scenario: Actuator probes and info endpoints are public without leaking health details
    Given I am not authenticated
    When I call GET '/actuator/health'
    Then The last request succeeded with the http status 'OK'
    And The health response has status 'UP' without details
    When I call GET '/actuator/health/liveness'
    Then The last request succeeded with the http status 'OK'
    When I call GET '/actuator/health/readiness'
    Then The last request succeeded with the http status 'OK'
    When I call GET '/actuator/info'
    Then The last request succeeded with the http status 'OK'

  Scenario: Invalid JWT tokens are rejected with 401
    Given I am connected with an 'expired' token
    When I call GET '/payment-requests'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected with an 'wrong-issuer' token
    When I call GET '/payment-requests'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected with an 'wrong-audience' token
    When I call GET '/payment-requests'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected with an 'invalid-signature' token
    When I call GET '/payment-requests'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''

  Scenario: Unknown routes are denied by default even for authenticated callers
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:request:read,payment:request:write'
    When I call GET '/unknown-route'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
