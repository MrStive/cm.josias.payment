package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_400_007;

import cm.josias.payment.domain.DomainException;

public class InvalidIdempotencyKeyException extends DomainException {

  public InvalidIdempotencyKeyException(String message) {
    super(PAYMENT_400_007, message);
  }
}
