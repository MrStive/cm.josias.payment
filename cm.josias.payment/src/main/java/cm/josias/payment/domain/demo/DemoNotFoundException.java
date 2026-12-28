package cm.josias.payment.domain.demo;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_404_000;

import cm.josias.payment.domain.DomainException;

public class DemoNotFoundException extends DomainException {

  public DemoNotFoundException() {
    super(PAYMENT_404_000);
  }
}
