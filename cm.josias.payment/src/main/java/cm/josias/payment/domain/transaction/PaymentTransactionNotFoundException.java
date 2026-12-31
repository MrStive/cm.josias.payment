package cm.josias.payment.domain.transaction;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class PaymentTransactionNotFoundException extends DomainException {

  public PaymentTransactionNotFoundException() {
    super(ErrorCodes.PAYMENT_404_005);
  }
}
