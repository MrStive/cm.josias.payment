package cm.josias.payment.domain.demo;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_409_000;

import cm.josias.payment.domain.DomainException;

public class DemoAlreadyExistsException extends DomainException {

  public DemoAlreadyExistsException() {
    super(PAYMENT_409_000);
  }
}
