package cm.josias.payment.domain.notification;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class InvalidNotificationStateException extends DomainException {

  public InvalidNotificationStateException(String detail) {
    super(ErrorCodes.PAYMENT_409_007, detail);
  }
}
