package cm.josias.payment.domain.transaction;

public enum TransactionStatus {
  INITIATED,
  PENDING,
  SUCCEEDED,
  FAILED,
  CANCELLED,
  EXPIRED
}
