package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_409_002;

import cm.josias.payment.domain.DomainException;

public class IdempotencyInProgressException extends DomainException {

  public IdempotencyInProgressException() {
    super(PAYMENT_409_002);
  }

  public IdempotencyInProgressException(String message) {
    super(PAYMENT_409_002, message);
  }
}
