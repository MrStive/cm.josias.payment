package cm.josias.payment.domain.audit;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_404_002;

import cm.josias.payment.domain.DomainException;

public class AuditLogNotFoundException extends DomainException {

  public AuditLogNotFoundException() {
    super(PAYMENT_404_002);
  }
}
