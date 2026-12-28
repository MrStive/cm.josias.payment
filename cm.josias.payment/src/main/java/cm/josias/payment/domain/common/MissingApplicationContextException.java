package cm.josias.payment.domain.common;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_403_001;

import cm.josias.payment.domain.DomainException;

public class MissingApplicationContextException extends DomainException {

  public MissingApplicationContextException() {
    super(PAYMENT_403_001);
  }

  public MissingApplicationContextException(String message) {
    super(PAYMENT_403_001, message);
  }
}
