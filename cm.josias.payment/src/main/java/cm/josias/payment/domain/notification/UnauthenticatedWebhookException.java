package cm.josias.payment.domain.notification;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class UnauthenticatedWebhookException extends DomainException {

  public UnauthenticatedWebhookException(String detail) {
    super(ErrorCodes.PAYMENT_401_001, detail);
  }
}
