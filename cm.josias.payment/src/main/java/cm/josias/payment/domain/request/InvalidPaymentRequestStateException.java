package cm.josias.payment.domain.request;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class InvalidPaymentRequestStateException extends DomainException {

  public InvalidPaymentRequestStateException(String detail) {
    super(ErrorCodes.PAYMENT_409_004, detail);
  }
}
