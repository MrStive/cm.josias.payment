package cm.josias.payment.domain.refund;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class RefundNotFoundException extends DomainException {

  public RefundNotFoundException() {
    super(ErrorCodes.PAYMENT_404_008);
  }
}
