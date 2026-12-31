package cm.josias.payment.domain.transaction;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class InvalidTransactionStateException extends DomainException {

  public InvalidTransactionStateException(String detail) {
    super(ErrorCodes.PAYMENT_409_006, detail);
  }
}
