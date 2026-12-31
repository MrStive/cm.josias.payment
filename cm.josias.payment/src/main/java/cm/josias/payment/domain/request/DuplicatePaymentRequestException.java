package cm.josias.payment.domain.request;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class DuplicatePaymentRequestException extends DomainException {

  public DuplicatePaymentRequestException() {
    super(ErrorCodes.PAYMENT_409_005);
  }
}
