package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_400_004;

import cm.josias.payment.domain.DomainException;

public class UnsupportedCurrencyException extends DomainException {

  public UnsupportedCurrencyException(String message) {
    super(PAYMENT_400_004, message);
  }
}
