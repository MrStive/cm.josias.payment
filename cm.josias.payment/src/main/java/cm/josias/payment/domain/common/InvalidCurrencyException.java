package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_400_003;

import cm.josias.payment.domain.DomainException;

public class InvalidCurrencyException extends DomainException {

  public InvalidCurrencyException(String message) {
    super(PAYMENT_400_003, message);
  }
}
