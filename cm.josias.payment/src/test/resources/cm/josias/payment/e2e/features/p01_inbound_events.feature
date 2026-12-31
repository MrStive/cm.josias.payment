@e2e
Feature: P01 Inbound payment request cancellation events, idempotency and quarantine

  Scenario: Cancel payment request via inbound Kafka event and ignore duplicate eventId
    When A PaymentRequestCancelRequested inbound event is sent on 'payment.inbound.events' with eventId '20000000-0000-4000-8000-000000000001', applicationId 'APP-ALPHA', paymentRequestId 'd4444444-4444-4444-8444-444444444444' and reason 'cancelled via event'
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                          | status    |
      | 20000000-0000-4000-8000-000000000001 | PaymentRequestCancelRequested | PROCESSED |
    And After max 15 seconds, payment request 'd4444444-4444-4444-8444-444444444444' has status 'CANCELLED' and version 1
    And After max 60 seconds, a 'PaymentCancelled' event is emitted on 'payment.domain.events' for payment request 'd4444444-4444-4444-8444-444444444444'
    When A PaymentRequestCancelRequested inbound event is sent on 'payment.inbound.events' with eventId '20000000-0000-4000-8000-000000000001', applicationId 'APP-ALPHA', paymentRequestId 'd4444444-4444-4444-8444-444444444444' and reason 'cancelled via event'
    Then Only 1 inbox entry should exist for event id '20000000-0000-4000-8000-000000000001'
    And After max 5 seconds, payment request 'd4444444-4444-4444-8444-444444444444' has status 'CANCELLED' and version 1

  Scenario: Quarantine invalid inbound messages without blocking subsequent events
    When An invalid raw inbound payload '{invalid-json-payload' is received on channel 'payment.inbound.events'
    Then After max 15 seconds, I should see that an invalid inbox event with status 'QUARANTINED' is persisted in the database
    When An inbound event without payload field is received on channel 'payment.inbound.events' with eventId '20000000-0000-4000-8000-000000000002' and eventType 'PaymentRequestCancelRequested'
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                          | status      | errorContains |
      | 20000000-0000-4000-8000-000000000002 | PaymentRequestCancelRequested | QUARANTINED | payload       |
    When An inbound event with invalid paymentRequestId 'not-a-uuid' is received on channel 'payment.inbound.events' with eventId '20000000-0000-4000-8000-000000000003'
    Then After max 15 seconds, I should see that the inbox event with the following data is persisted in the database
      | id                                   | type                          | status      |
      | 20000000-0000-4000-8000-000000000003 | PaymentRequestCancelRequested | QUARANTINED |
