package cm.josias.payment.domain.reconciliation;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCodes;

public class ReconciliationAnomalyNotFoundException extends DomainException {

  public ReconciliationAnomalyNotFoundException() {
    super(ErrorCodes.PAYMENT_404_009);
  }
}
