@e2e
Feature: Demo Deleting

  Scenario: Delete an existing Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write,demo:read'
    And I assume that the demos with the following data are inside the database
      | id                                   | reference | name                     | description                          | deleted |
      | 66666666-6666-4666-8666-666666666666 | DEMO-300  | DeleteTarget_InitialDemo | DeleteTarget_InitialDemo_Description | false   |
    When I delete the Demo identified by '66666666-6666-4666-8666-666666666666'
    Then After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | reference | name                     | description                          | deleted |
      | 66666666-6666-4666-8666-666666666666 | DEMO-300  | DeleteTarget_InitialDemo | DeleteTarget_InitialDemo_Description | true    |
    And After max 60 seconds, I should see that an event with the following data has been emitted through the channel 'payment.domain.events'
      | eventType    | id                                   |
      | DEMO_DELETED | 66666666-6666-4666-8666-666666666666 |
    And After max 10 seconds, the outbox table should have no pending rows for the last demo
    When I try to fetch demo identified by '66666666-6666-4666-8666-666666666666'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'
    When I try to delete the Demo identified by '66666666-6666-4666-8666-666666666666'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'

  Scenario: Try to delete a non existing or soft-deleted Demo
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:write'
    And I assume that the demos with the following data are not inside the database
      | id                                   |
      | 99999999-9999-4999-8999-999999999999 |
    When I try to delete the Demo identified by '99999999-9999-4999-8999-999999999999'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'
    When I try to delete the Demo identified by '33333333-3333-4333-8333-333333333333'
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-000'

  Scenario: Try to delete a Demo without permission or authentication
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes ''
    And I assume that the demos with the following data are inside the database
      | id                                   | reference | name                       | description                            | deleted |
      | 77777777-7777-4777-8777-777777777777 | DEMO-301  | ExistingDemo_ConflictName1 | ExistingDemo_ConflictName1_Description | false   |
    When I try to delete the Demo identified by '77777777-7777-4777-8777-777777777777'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as user id 'ee600019-5d11-4834-a83c-c89e7e940d22' with the scopes 'demo:read'
    When I try to delete the Demo identified by '77777777-7777-4777-8777-777777777777'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am not authenticated
    When I try to delete the Demo identified by '77777777-7777-4777-8777-777777777777'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
