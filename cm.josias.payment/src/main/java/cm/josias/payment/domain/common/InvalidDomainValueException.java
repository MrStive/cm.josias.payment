package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_400_002;

import cm.josias.payment.domain.DomainException;

public class InvalidDomainValueException extends DomainException {

  public InvalidDomainValueException(String message) {
    super(PAYMENT_400_002, message);
  }
}
