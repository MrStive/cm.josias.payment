package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_400_005;

import cm.josias.payment.domain.DomainException;

public class InvalidAmountException extends DomainException {

  public InvalidAmountException(String message) {
    super(PAYMENT_400_005, message);
  }
}
