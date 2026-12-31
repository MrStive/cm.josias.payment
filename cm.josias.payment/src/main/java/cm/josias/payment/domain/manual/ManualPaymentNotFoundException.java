package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class ManualPaymentNotFoundException extends DomainException {

  public ManualPaymentNotFoundException() {
    super(ErrorCodes.PAYMENT_404_007);
  }
}
