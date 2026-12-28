@e2e
Feature: Demo Creating

  Scenario: Create Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that no demo with the following name is inside the database
      | name           |
      | CreateDemoName |
    When I create the Demo with the following data
      | name           | description                |
      | CreateDemoName | CreateDemoName_Description |
    Then After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | name           | reference | description                | deleted |
      | CreateDemoName | DEMO-*    | CreateDemoName_Description | false   |
    And After max 60 seconds, I should see that an event with the following data has been emitted through the channel 'payment.domain.events'
      | eventType    | name           | reference | description                |
      | DEMO_CREATED | CreateDemoName | DEMO-*    | CreateDemoName_Description |
    And After max 10 seconds, the outbox table should have no pending rows for the last demo

  Scenario: Create Demo without description
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that no demo with the following name is inside the database
      | name                 |
      | CreateDemoNoDescName |
    When I create the Demo with the following data
      | name                 | description |
      | CreateDemoNoDescName |             |
    Then After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | name                 | reference | description | deleted |
      | CreateDemoNoDescName | DEMO-*    |             | false   |
    And After max 60 seconds, I should see that an event with the following data has been emitted through the channel 'payment.domain.events'
      | eventType    | name                 | reference | description |
      | DEMO_CREATED | CreateDemoNoDescName | DEMO-*    |             |

  Scenario: Reuse the name of a soft-deleted Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are inside the database
      | id                                   | name                      | reference | description                           | deleted |
      | a3333333-3333-4333-8333-333333333333 | FetchDemo_DeletedReusable | DEMO-004  | FetchDemo_DeletedReusable_Description | true    |
    When I create the Demo with the following data
      | name                      | description             |
      | FetchDemo_DeletedReusable | Reused_Name_Description |
    Then After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | name                      | reference | description             | deleted |
      | FetchDemo_DeletedReusable | DEMO-*    | Reused_Name_Description | false   |

  Scenario: Try to create a Demo when one with the same name already exists
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are inside the database
      | id                                   | name            | reference | description                 | deleted |
      | 11111111-1111-4111-8111-111111111111 | FetchDemo_Name1 | DEMO-001  | FetchDemo_Name1_Description | false   |
    When I try to create a new Demo with the following data
      | name            | description                 |
      | FetchDemo_Name1 | FetchDemo_Name1_Description |
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-000'
    And No 'DEMO_CREATED' event should be emitted for demo name 'FetchDemo_Name1'

  Scenario: Try to create a Demo with invalid payloads
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    When I try to create a new Demo with raw payload '{"name":"","description":"bad"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'
    When I try to create a new Demo with raw payload '{"name":"   ","description":"bad"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'
    When I try to create a new Demo with raw payload '{"description":"missing name"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'
    When I try to create a new Demo with raw payload '{invalid-json'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'

  Scenario: Try to create a Demo without permission
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes ''
    When I try to create a new Demo with the following data
      | name | description |
      | abc  | desc        |
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    When I try to create a new Demo with the following data
      | name | description |
      | abc  | desc        |
    Then The last request failed with the http status 'FORBIDDEN' and error code ''

  Scenario: Try to create a Demo without authentication
    Given I am not authenticated
    When I try to create a new Demo with the following data
      | name | description |
      | abc  | desc        |
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
