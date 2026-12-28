package cm.josias.payment.domain.provider;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_422_001;

import cm.josias.payment.domain.DomainException;

public class PaymentProviderUnavailableException extends DomainException {

  public PaymentProviderUnavailableException(String message) {
    super(PAYMENT_422_001, message);
  }
}
