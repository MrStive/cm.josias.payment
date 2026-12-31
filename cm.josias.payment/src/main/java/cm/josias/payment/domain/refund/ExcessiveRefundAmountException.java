package cm.josias.payment.domain.refund;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class ExcessiveRefundAmountException extends DomainException {

  public ExcessiveRefundAmountException(String detail) {
    super(ErrorCodes.PAYMENT_422_004, detail);
  }
}
