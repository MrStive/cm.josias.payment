package cm.josias.payment.domain.refund;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class InvalidRefundStateException extends DomainException {

  public InvalidRefundStateException(String detail) {
    super(ErrorCodes.PAYMENT_409_009, detail);
  }
}
