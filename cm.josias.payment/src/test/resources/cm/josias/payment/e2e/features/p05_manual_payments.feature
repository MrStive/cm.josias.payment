@e2e
Feature: P05 Manual payments, evidences, duplicate detection, validation, correction and cancellation

  Scenario: Scenario D - Record cash payment idempotently, flag duplicate without rejecting and inspect receipt
    Given I am connected as application 'APP-ALPHA' and user id 'USER-ADMIN-12' with the scopes 'payment:manual:write,payment:manual:read'
    When I record a manual payment with idempotency key 'idem-mp-cash-1' and body '{"amount":100000,"currency":"XAF","paymentMethod":"CASH","payerReference":"USER-458","externalReference":"OP-2026-00125","sourceSystem":"APP-ALPHA","recordedBy":"USER-ADMIN-12","receivedAt":"2026-12-23T10:30:00+01:00","description":"Paiement recu en especes"}'
    Then The last request succeeded with the http status 'CREATED'
    And The manual payment response has status 'RECORDED' and potentialDuplicate 'false'
    And After max 60 seconds, a 'PaymentRecorded' event is emitted on 'payment.domain.events' for the remembered manual payment
    When I record a manual payment with idempotency key 'idem-mp-cash-1' and body '{"amount":100000,"currency":"XAF","paymentMethod":"CASH","payerReference":"USER-458","externalReference":"OP-2026-00125","sourceSystem":"APP-ALPHA","recordedBy":"USER-ADMIN-12","receivedAt":"2026-12-23T10:30:00+01:00","description":"Paiement recu en especes"}'
    Then The last request succeeded with the http status 'CREATED'
    And The replayed manual payment id matches the remembered manual payment id
    When I fetch the remembered manual payment receipt
    Then The last request succeeded with the http status 'OK'
    And The manual payment receipt has status 'RECORDED' and externalReference 'OP-2026-00125'
    When I record a manual payment with idempotency key 'idem-mp-cash-2' and body '{"amount":100000,"currency":"XAF","paymentMethod":"CASH","payerReference":"USER-458","externalReference":"OP-2026-00125","sourceSystem":"APP-ALPHA","recordedBy":"USER-ADMIN-12","receivedAt":"2026-12-23T11:00:00+01:00","description":"Second paiement legitime similaire"}'
    Then The last request succeeded with the http status 'CREATED'
    And The manual payment response has status 'RECORDED' and potentialDuplicate 'true'

  Scenario: Scenario E - External Mobile Money with evidence, validation, traced correction and controlled cancellation
    Given I am connected as application 'APP-ALPHA' and user id 'USER-ADMIN-12' with the scopes 'payment:manual:write,payment:manual:read,payment:manual:validate'
    When I record a manual payment with idempotency key 'idem-mp-om-1' and body '{"amount":75000,"currency":"XAF","paymentMethod":"ORANGE_MONEY","payerReference":"USER-900","externalReference":"EXT-OM-2026-1","externalTransferReference":"OM-TRANS-777","recordedBy":"USER-ADMIN-12","receivedAt":"2026-12-23T10:30:00+01:00","requiresValidation":true,"evidences":[{"fileReference":"s3://proofs/om-777.png","fileType":"image/png","uploadedBy":"USER-ADMIN-12"}]}'
    Then The last request succeeded with the http status 'CREATED'
    And The manual payment response has status 'PENDING_VALIDATION' and potentialDuplicate 'false'
    When I attach evidence to the remembered manual payment with body '{"fileReference":"s3://proofs/om-777-2.pdf","fileType":"application/pdf","uploadedBy":"USER-ADMIN-12"}'
    Then The last request succeeded with the http status 'CREATED'
    When I fetch the remembered manual payment evidences
    Then The last request succeeded with the http status 'OK'
    And The evidences list has size 2
    When I validate the remembered manual payment with idempotency key 'idem-mp-val-1' and body '{"validatedBy":"CHECKER-1","reason":"Transfer verified"}'
    Then The last request succeeded with the http status 'OK'
    And The manual payment response has status 'VALIDATED' and potentialDuplicate 'false'
    And After max 60 seconds, a 'PaymentValidated' event is emitted on 'payment.domain.events' for the remembered manual payment
    When I correct the remembered manual payment with idempotency key 'idem-mp-corr-1' and body '{"correctedBy":"ADMIN-2","reason":"Correction montant","amount":72000,"currency":"XAF","paymentMethod":"ORANGE_MONEY","payerReference":"USER-900","externalReference":"EXT-OM-2026-1","externalTransferReference":"OM-TRANS-777","receivedAt":"2026-12-23T10:30:00+01:00","description":"Montant corrige"}'
    Then The last request succeeded with the http status 'OK'
    And The manual payment response has amount 72000
    And After max 60 seconds, a 'PaymentRecordCorrected' event is emitted on 'payment.domain.events' for the remembered manual payment
    When I fetch the remembered manual payment corrections
    Then The last request succeeded with the http status 'OK'
    And The corrections list contains previous amount '75000' and new amount '72000'
    When I cancel the remembered manual payment with idempotency key 'idem-mp-cancel-1' and body '{"cancelledBy":"ADMIN-3","reason":"Annulation tracee"}'
    Then The last request succeeded with the http status 'OK'
    And The manual payment response has status 'CANCELLED' and potentialDuplicate 'false'
    And After max 60 seconds, a 'PaymentRecordCancelled' event is emitted on 'payment.domain.events' for the remembered manual payment
    When I fetch the remembered manual payment history
    Then The last request succeeded with the http status 'OK'
    And The manual payment history contains transitions 'PENDING_VALIDATION,VALIDATED,CANCELLED'
    When I correct the remembered manual payment with idempotency key 'idem-mp-corr-after' and body '{"correctedBy":"ADMIN-2","reason":"Interdit apres annulation","amount":1000,"currency":"XAF","paymentMethod":"ORANGE_MONEY","payerReference":"USER-900","externalReference":"EXT-OM-2026-1","receivedAt":"2026-12-23T10:30:00+01:00"}'
    Then The last request failed with the http status 'CONFLICT' and error code 'PAYMENT-409-008'

  Scenario: Reject pending manual payment and enforce authentication, scopes and cross-application isolation
    Given I am not authenticated
    When I call GET '/manual-payments'
    Then The last request failed with the http status 'UNAUTHORIZED' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'USER-101' with the scopes 'payment:manual:write,payment:manual:read'
    When I record a manual payment with idempotency key 'idem-mp-rej-1' and body '{"amount":20000,"currency":"XAF","paymentMethod":"BANK_DEPOSIT","payerReference":"USER-500","externalReference":"EXT-BD-1","recordedBy":"USER-101","receivedAt":"2026-12-23T10:30:00+01:00","requiresValidation":true}'
    Then The last request succeeded with the http status 'CREATED'
    When I reject the remembered manual payment with idempotency key 'idem-mp-rej-forb' and body '{"rejectedBy":"CHECKER-1","reason":"No scope"}'
    Then The last request failed with the http status 'FORBIDDEN' and error code ''
    Given I am connected as application 'APP-ALPHA' and user id 'CHECKER-1' with the scopes 'payment:manual:validate'
    When I reject the remembered manual payment with idempotency key 'idem-mp-rej-ok' and body '{"rejectedBy":"CHECKER-1","reason":"Receipt missing"}'
    Then The last request succeeded with the http status 'OK'
    And The manual payment response has status 'REJECTED' and potentialDuplicate 'false'
    And After max 60 seconds, a 'PaymentRejected' event is emitted on 'payment.domain.events' for the remembered manual payment
    Given I am connected as application 'APP-BETA' and user id 'USER-202' with the scopes 'payment:manual:read'
    When I fetch the remembered manual payment as another application
    Then The last request failed with the http status 'NOT_FOUND' and error code 'PAYMENT-404-007'
