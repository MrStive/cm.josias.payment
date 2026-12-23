@e2e
Feature: Sync demo after receiving DEMO_SYNC_REQUESTED events

  Scenario: Create a new Demo after receiving DEMO_SYNC_REQUESTED without emitting outbound events
    Given I assume that the demos with the following data are not inside the database
      | id                                   |
      | 88888888-8888-4888-8888-888888888888 |
    When An inbound event with the following data is received
      | eventType           | channel              | eventId                              | demoId                               | name            | description    |
      | DEMO_SYNC_REQUESTED | payment.demo.inbound | 10000000-0000-4000-8000-000000000001 | 88888888-8888-4888-8888-888888888888 | SyncCreatedDemo | Sync_Created_1 |
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status    |
      | 10000000-0000-4000-8000-000000000001 | DEMO_SYNC_REQUESTED | PROCESSED |
    And After max 15 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name            | reference | description    | deleted |
      | 88888888-8888-4888-8888-888888888888 | SyncCreatedDemo | DEMO-*    | Sync_Created_1 | false   |
    And The demo identified by '88888888-8888-4888-8888-888888888888' in database should still have version 1
    And No outbound event should be emitted for demo id '88888888-8888-4888-8888-888888888888'

  Scenario: Update an existing Liquibase fixture Demo after receiving DEMO_SYNC_REQUESTED
    Given I assume that the demos with the following data are inside the database
      | id                                   | reference | name                         | description                              | deleted |
      | a2222222-2222-4222-8222-222222222222 | DEMO-200  | SyncUpdateTarget_InitialDemo | SyncUpdateTarget_InitialDemo_Description | false   |
    When An inbound event with the following data is received
      | eventType           | channel              | eventId                              | demoId                               | name                         | description                              |
      | DEMO_SYNC_REQUESTED | payment.demo.inbound | 10000000-0000-4000-8000-000000000002 | a2222222-2222-4222-8222-222222222222 | SyncUpdateTarget_UpdatedDemo | SyncUpdateTarget_UpdatedDemo_Description |
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status    |
      | 10000000-0000-4000-8000-000000000002 | DEMO_SYNC_REQUESTED | PROCESSED |
    And After max 15 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name                         | reference | description                              | deleted |
      | a2222222-2222-4222-8222-222222222222 | SyncUpdateTarget_UpdatedDemo | DEMO-200  | SyncUpdateTarget_UpdatedDemo_Description | false   |
    And I should see that the Demo's immutable fields have not been modified
      | id                                   | reference |
      | a2222222-2222-4222-8222-222222222222 | DEMO-200  |
    And No outbound event should be emitted for demo id 'a2222222-2222-4222-8222-222222222222'

  Scenario: Create a Demo without description from DEMO_SYNC_REQUESTED
    Given I assume that the demos with the following data are not inside the database
      | id                                   |
      | 88888888-8888-4888-8888-888888888889 |
    When An inbound event with the following data is received
      | eventType           | channel              | eventId                              | demoId                               | name           | description |
      | DEMO_SYNC_REQUESTED | payment.demo.inbound | 10000000-0000-4000-8000-000000000003 | 88888888-8888-4888-8888-888888888889 | SyncNoDescDemo |             |
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status    |
      | 10000000-0000-4000-8000-000000000003 | DEMO_SYNC_REQUESTED | PROCESSED |
    And After max 15 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name           | reference | description | deleted |
      | 88888888-8888-4888-8888-888888888889 | SyncNoDescDemo | DEMO-*    |             | false   |

  Scenario: Ignore duplicate eventId without side effects
    Given I assume that the demos with the following data are not inside the database
      | id                                   |
      | 88888888-8888-4888-8888-888888888890 |
    When An inbound event with the following data is received
      | eventType           | channel              | eventId                              | demoId                               | name         | description |
      | DEMO_SYNC_REQUESTED | payment.demo.inbound | 10000000-0000-4000-8000-000000000004 | 88888888-8888-4888-8888-888888888890 | SyncIdemDemo | First       |
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status    |
      | 10000000-0000-4000-8000-000000000004 | DEMO_SYNC_REQUESTED | PROCESSED |
    And The demo identified by '88888888-8888-4888-8888-888888888890' in database should still have version 1
    When An inbound event with the following data is received
      | eventType           | channel              | eventId                              | demoId                               | name         | description |
      | DEMO_SYNC_REQUESTED | payment.demo.inbound | 10000000-0000-4000-8000-000000000004 | 88888888-8888-4888-8888-888888888890 | SyncIdemDemo | Duplicate   |
    Then Only 1 inbox entry should exist for event id '10000000-0000-4000-8000-000000000004'
    And After max 5 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name         | reference | description | deleted |
      | 88888888-8888-4888-8888-888888888890 | SyncIdemDemo | DEMO-*    | First       | false   |
    And The demo identified by '88888888-8888-4888-8888-888888888890' in database should still have version 1

  Scenario: Quarantine invalid inbound messages and keep processing subsequent valid events
    When An invalid raw inbound payload '{invalid-json-payload' is received on channel 'payment.demo.inbound'
    Then After max 15 seconds, I should see that an invalid inbox event with status 'QUARANTINED' is persisted in the database
    When An inbound event with the following data is received
      | eventType          | channel              | eventId                              | demoId                               | name | description |
      | UNKNOWN_EVENT_TYPE | payment.demo.inbound | 10000000-0000-4000-8000-000000000005 | 88888888-8888-4888-8888-888888888891 | x    | y           |
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type               | status      | errorContains                  |
      | 10000000-0000-4000-8000-000000000005 | UNKNOWN_EVENT_TYPE | QUARANTINED | unsupported inbound event type |
    When An inbound event without payload field is received on channel 'payment.demo.inbound' with eventId '10000000-0000-4000-8000-000000000006' and eventType 'DEMO_SYNC_REQUESTED'
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status      | errorContains       |
      | 10000000-0000-4000-8000-000000000006 | DEMO_SYNC_REQUESTED | QUARANTINED | payload is required |
    When An inbound event with invalid demoId 'not-a-uuid' is received on channel 'payment.demo.inbound' with eventId '10000000-0000-4000-8000-000000000007'
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status      | errorContains   |
      | 10000000-0000-4000-8000-000000000007 | DEMO_SYNC_REQUESTED | QUARANTINED | invalid payload |
    When An inbound event with the following data is received
      | eventType           | channel              | eventId                              | demoId                               | name            | description |
      | DEMO_SYNC_REQUESTED | payment.demo.inbound | 10000000-0000-4000-8000-000000000008 | 88888888-8888-4888-8888-888888888892 | SyncAfterErrors | Healthy     |
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                | status    |
      | 10000000-0000-4000-8000-000000000008 | DEMO_SYNC_REQUESTED | PROCESSED |
    And After max 15 seconds, I should see that the demo with the following data is persisted in the database
      | id                                   | name            | reference | description | deleted |
      | 88888888-8888-4888-8888-888888888892 | SyncAfterErrors | DEMO-*    | Healthy     | false   |
