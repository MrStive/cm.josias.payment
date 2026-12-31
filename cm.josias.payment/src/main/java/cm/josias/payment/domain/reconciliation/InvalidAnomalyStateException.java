package cm.josias.payment.domain.reconciliation;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class InvalidAnomalyStateException extends DomainException {

  public InvalidAnomalyStateException(String detail) {
    super(ErrorCodes.PAYMENT_409_010, detail);
  }
}
