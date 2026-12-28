@e2e
Feature: Demo - Fetch Demo By Id

  Scenario: Fetch Demo by id
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    And I assume that the demos with the following data are inside the database
      | id                                   | name            | reference | description                 | deleted |
      | 11111111-1111-4111-8111-111111111111 | FetchDemo_Name1 | DEMO-001  | FetchDemo_Name1_Description | false   |
    When I fetch demo identified by '11111111-1111-4111-8111-111111111111'
    Then I should see that demo with the following data has been fetched
      | id                                   | name            | reference | description                 |
      | 11111111-1111-4111-8111-111111111111 | FetchDemo_Name1 | DEMO-001  | FetchDemo_Name1_Description |

  Scenario: Fetch soft-deleted Demo returns 404
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    And I assume that the demos with the following data are inside the database
      | id                                   | name              | reference | description                   | deleted |
      | 33333333-3333-4333-8333-333333333333 | FetchDemo_Deleted | DEMO-003  | FetchDemo_Deleted_Description | true    |
    When I try to fetch demo identified by '33333333-3333-4333-8333-333333333333'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'

  Scenario: Fetch Non Existent Demo and propagate X-Request-Id
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    And I use the request id 'trace-e2e-12345'
    And I assume that the demos with the following data are not inside the database
      | id                                   |
      | 99999999-9999-4999-8999-999999999999 |
    When I try to fetch demo identified by '99999999-9999-4999-8999-999999999999'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'
    And The last error response has path '/demos/99999999-9999-4999-8999-999999999999' and traceId 'trace-e2e-12345'

  Scenario: Fetch Demo with malformed UUID
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    When I try to fetch demo identified by 'not-a-uuid'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'

  Scenario: Fetch Demo By Id without the necessary permission
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes ''
    And I assume that the demos with the following data are inside the database
      | id                                   | name            | reference | description                 | deleted |
      | 22222222-2222-4222-8222-222222222222 | FetchDemo_Name2 | DEMO-002  | FetchDemo_Name2_Description | false   |
    When I try to fetch demo identified by '22222222-2222-4222-8222-222222222222'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    When I try to fetch demo identified by '22222222-2222-4222-8222-222222222222'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''

  Scenario: Fetch Demo By Id without authentication
    Given I am not authenticated
    When I try to fetch demo identified by '11111111-1111-4111-8111-111111111111'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
