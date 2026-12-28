package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.audit.PaymentAuditEntry;

/** Append-only port recording immutable audit trail entries. */
public interface PaymentAuditLogger {

  void log(PaymentAuditEntry entry);
}
