package cm.josias.payment.domain.notification;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class PaymentNotificationNotFoundException extends DomainException {

  public PaymentNotificationNotFoundException() {
    super(ErrorCodes.PAYMENT_404_006);
  }
}
