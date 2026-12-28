package cm.josias.payment.domain.provider;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_404_003;

import cm.josias.payment.domain.DomainException;

public class PaymentProviderNotFoundException extends DomainException {

  public PaymentProviderNotFoundException() {
    super(PAYMENT_404_003);
  }
}
