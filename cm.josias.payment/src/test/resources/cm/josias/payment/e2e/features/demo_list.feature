@e2e
Feature: Demo - Fetch All

  Scenario: Fetch all Demos excluding soft-deleted rows
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    And I assume that the demos with the following data are inside the database
      | id                                   | name              | reference | description                   | deleted |
      | 11111111-1111-4111-8111-111111111111 | FetchDemo_Name1   | DEMO-001  | FetchDemo_Name1_Description   | false   |
      | 22222222-2222-4222-8222-222222222222 | FetchDemo_Name2   | DEMO-002  | FetchDemo_Name2_Description   | false   |
      | 33333333-3333-4333-8333-333333333333 | FetchDemo_Deleted | DEMO-003  | FetchDemo_Deleted_Description | true    |
    When I fetch all demos
    Then I should see that the following demos are among the fetched ones
      | id                                   | name            | reference | description                 |
      | 11111111-1111-4111-8111-111111111111 | FetchDemo_Name1 | DEMO-001  | FetchDemo_Name1_Description |
      | 22222222-2222-4222-8222-222222222222 | FetchDemo_Name2 | DEMO-002  | FetchDemo_Name2_Description |
    And I should see that the following demos are not among the fetched ones
      | id                                   |
      | 33333333-3333-4333-8333-333333333333 |

  Scenario: Paginate demos deterministically with distinct items per page
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    When I fetch all demos with page 0 and size 1
    Then I should see that 1 demo has been fetched
    When I fetch all demos with page 1 and size 1
    Then I should see that 1 demo has been fetched
    And I should see that the fetched demo differs from the previous page

  Scenario: Reject invalid pagination parameters
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    When I try to fetch all demos with page -1 and size 10
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'
    When I try to fetch all demos with page 0 and size 0
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'
    When I try to fetch all demos with page 0 and size 101
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'

  Scenario: Fetch all demos without the necessary permission
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes ''
    When I try to fetch all demos with page 0 and size 10
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    When I try to fetch all demos with page 0 and size 10
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'other:read'
    When I try to fetch all demos with page 0 and size 10
    Then The last request failed with the http status 'FORBIDDEN' and error code ''

  Scenario: Fetch all demos without authentication
    Given I am not authenticated
    When I try to fetch all demos with page 0 and size 10
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
