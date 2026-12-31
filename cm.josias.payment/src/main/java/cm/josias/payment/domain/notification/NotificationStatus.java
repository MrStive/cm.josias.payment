package cm.josias.payment.domain.notification;

public enum NotificationStatus {
  RECEIVED,
  PROCESSED,
  DUPLICATE,
  REJECTED_UNAUTHENTICATED,
  QUARANTINED,
  FAILED
}
