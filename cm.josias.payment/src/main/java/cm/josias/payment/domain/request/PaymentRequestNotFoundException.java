package cm.josias.payment.domain.request;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class PaymentRequestNotFoundException extends DomainException {

  public PaymentRequestNotFoundException() {
    super(ErrorCodes.PAYMENT_404_004);
  }
}
