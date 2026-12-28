package cm.josias.payment.domain.provider;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_409_003;

import cm.josias.payment.domain.DomainException;

public class PaymentProviderAlreadyExistsException extends DomainException {

  public PaymentProviderAlreadyExistsException() {
    super(PAYMENT_409_003);
  }
}
