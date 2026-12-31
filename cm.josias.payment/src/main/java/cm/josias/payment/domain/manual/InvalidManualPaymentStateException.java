package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class InvalidManualPaymentStateException extends DomainException {

  public InvalidManualPaymentStateException(String detail) {
    super(ErrorCodes.PAYMENT_409_008, detail);
  }
}
