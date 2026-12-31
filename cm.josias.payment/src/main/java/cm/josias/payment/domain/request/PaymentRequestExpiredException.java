package cm.josias.payment.domain.request;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class PaymentRequestExpiredException extends DomainException {

  public PaymentRequestExpiredException() {
    super(ErrorCodes.PAYMENT_422_003);
  }
}
