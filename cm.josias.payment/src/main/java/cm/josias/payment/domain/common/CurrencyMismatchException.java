package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_400_006;

import cm.josias.payment.domain.DomainException;

public class CurrencyMismatchException extends DomainException {

  public CurrencyMismatchException(String message) {
    super(PAYMENT_400_006, message);
  }
}
