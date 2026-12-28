package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_409_001;

import cm.josias.payment.domain.DomainException;

public class IdempotencyConflictException extends DomainException {

  public IdempotencyConflictException() {
    super(PAYMENT_409_001);
  }

  public IdempotencyConflictException(String message) {
    super(PAYMENT_409_001, message);
  }
}
