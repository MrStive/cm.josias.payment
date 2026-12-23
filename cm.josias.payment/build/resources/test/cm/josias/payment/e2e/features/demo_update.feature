@e2e
Feature: Demo Updating

  Scenario: Update an existing Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are inside the database
      | id                                   | reference | name                     | description                          | deleted |
      | 44444444-4444-4444-8444-444444444444 | DEMO-102  | UpdateTarget_InitialDemo | UpdateTarget_InitialDemo_Description | false   |
    When I update the Demo identified by '44444444-4444-4444-8444-444444444444' with the following data
      | name                     | description                          |
      | UpdateTarget_UpdatedDemo | UpdateTarget_UpdatedDemo_Description |
    Then After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name                     | reference | description                          | deleted |
      | 44444444-4444-4444-8444-444444444444 | UpdateTarget_UpdatedDemo | DEMO-102  | UpdateTarget_UpdatedDemo_Description | false   |
    And I should see that the Demo's immutable fields have not been modified
      | id                                   | reference |
      | 44444444-4444-4444-8444-444444444444 | DEMO-102  |
    And After max 60 seconds, I should see that an event with the following data has been emitted through the channel 'payment.domain.events'
      | eventType    | id                                   | name                     | reference | description                          |
      | DEMO_UPDATED | 44444444-4444-4444-8444-444444444444 | UpdateTarget_UpdatedDemo | DEMO-102  | UpdateTarget_UpdatedDemo_Description |
    And After max 10 seconds, the outbox table should have no pending rows for the last demo

  Scenario: Update an existing Demo keeping its current name
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are inside the database
      | id                                   | reference | name                      | description                           | deleted |
      | a1111111-1111-4111-8111-111111111111 | DEMO-103  | UpdateSameName_TargetDemo | UpdateSameName_TargetDemo_Description | false   |
    When I update the Demo identified by 'a1111111-1111-4111-8111-111111111111' with the following data
      | name                      | description                   |
      | UpdateSameName_TargetDemo | UpdateSameName_NewDescription |
    Then After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name                      | reference | description                   | deleted |
      | a1111111-1111-4111-8111-111111111111 | UpdateSameName_TargetDemo | DEMO-103  | UpdateSameName_NewDescription | false   |
    And After max 60 seconds, I should see that an event with the following data has been emitted through the channel 'payment.domain.events'
      | eventType    | id                                   | name                      | reference | description                   |
      | DEMO_UPDATED | a1111111-1111-4111-8111-111111111111 | UpdateSameName_TargetDemo | DEMO-103  | UpdateSameName_NewDescription |

  Scenario: Try to update a non existing or soft-deleted Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are not inside the database
      | id                                   |
      | 99999999-9999-4999-8999-999999999999 |
    When I try to update the Demo identified by '99999999-9999-4999-8999-999999999999' with the following data
      | name                     | description                          |
      | UpdateTarget_UpdatedDemo | UpdateTarget_UpdatedDemo_Description |
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'
    When I try to update the Demo identified by '33333333-3333-4333-8333-333333333333' with the following data
      | name                     | description                          |
      | UpdateTarget_UpdatedDemo | UpdateTarget_UpdatedDemo_Description |
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'

  Scenario: Try to update a Demo using a name already used by another Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are inside the database
      | id                                   | reference | name                       | description                            | deleted |
      | 55555555-5555-4555-8555-555555555555 | DEMO-110  | ExistingDemo_ConflictName  | ExistingDemo_ConflictName_Description  | false   |
      | 77777777-7777-4777-8777-777777777777 | DEMO-301  | ExistingDemo_ConflictName1 | ExistingDemo_ConflictName1_Description | false   |
    When I try to update the Demo identified by '77777777-7777-4777-8777-777777777777' with the following data
      | name                      | description                           |
      | ExistingDemo_ConflictName | ExistingDemo_ConflictName_Description |
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-000'

  Scenario: Try to update a Demo with invalid payloads
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    When I try to update the Demo identified by '11111111-1111-4111-8111-111111111111' with raw payload '{"name":"   ","description":"bad"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'
    When I try to update the Demo identified by '11111111-1111-4111-8111-111111111111' with raw payload '{"name":"missing-desc"}'
    Then The last request failed with the http status 'BAD_REQUEST' and error code 'PAYMENT-400-VALIDATION'

  Scenario: Try to update a Demo without permission or authentication
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes ''
    When I try to update the Demo identified by '55555555-5555-4555-8555-555555555555' with the following data
      | name                      | description                           |
      | ExistingDemo_ConflictName | ExistingDemo_ConflictName_Description |
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    When I try to update the Demo identified by '55555555-5555-4555-8555-555555555555' with the following data
      | name                      | description                           |
      | ExistingDemo_ConflictName | ExistingDemo_ConflictName_Description |
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am not authenticated
    When I try to update the Demo identified by '55555555-5555-4555-8555-555555555555' with the following data
      | name                      | description                           |
      | ExistingDemo_ConflictName | ExistingDemo_ConflictName_Description |
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
