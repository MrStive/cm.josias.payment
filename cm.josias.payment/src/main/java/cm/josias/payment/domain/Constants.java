package cm.josias.payment.domain;

public final class Constants {

  private Constants() {}

  public static final String PATH_AUDIT_LOGS = "/audit-logs";
  public static final String PATH_AUDIT_LOG_ID = PATH_AUDIT_LOGS + "/{auditId}";
  public static final String PATH_ADMIN_AUDIT_LOGS = "/admin/audit-logs";
  public static final String PATH_ADMIN_PROVIDERS = "/admin/providers";
  public static final String PATH_ADMIN_PROVIDER_ID = PATH_ADMIN_PROVIDERS + "/{providerId}";
  public static final String PATH_ADMIN_PROVIDER_ACTIVATION =
      PATH_ADMIN_PROVIDER_ID + "/activation";
  public static final String PATH_PAYMENT_METHODS = "/payment-methods";
  public static final String PATH_PAYMENT_REQUESTS = "/payment-requests";
  public static final String PATH_PAYMENT_REQUEST_ID = PATH_PAYMENT_REQUESTS + "/{requestId}";
  public static final String PATH_PAYMENT_REQUEST_HISTORY = PATH_PAYMENT_REQUEST_ID + "/history";
  public static final String PATH_PAYMENT_REQUEST_CANCEL = PATH_PAYMENT_REQUEST_ID + "/cancel";
  public static final String PATH_PAYMENT_REQUEST_TRANSACTIONS =
      PATH_PAYMENT_REQUEST_ID + "/transactions";
  public static final String PATH_ADMIN_PAYMENT_REQUESTS_EXPIRE = "/admin/payment-requests/expire";
  public static final String PATH_TRANSACTIONS = "/transactions";
  public static final String PATH_TRANSACTION_ID = PATH_TRANSACTIONS + "/{transactionId}";
  public static final String PATH_TRANSACTION_HISTORY = PATH_TRANSACTION_ID + "/history";
  public static final String PATH_TRANSACTION_RECEIPT = PATH_TRANSACTION_ID + "/receipt";
  public static final String PATH_TRANSACTION_CANCEL = PATH_TRANSACTION_ID + "/cancel";
  public static final String PATH_TRANSACTION_VERIFY = PATH_TRANSACTION_ID + "/verify";
  public static final String PATH_WEBHOOK_PROVIDER = "/webhooks/{providerCode}";
  public static final String PATH_ADMIN_NOTIFICATIONS = "/admin/notifications";
  public static final String PATH_ADMIN_NOTIFICATION_ID =
      PATH_ADMIN_NOTIFICATIONS + "/{notificationId}";
  public static final String PATH_ADMIN_NOTIFICATION_REPLAY =
      PATH_ADMIN_NOTIFICATION_ID + "/replay";
  public static final String PATH_MANUAL_PAYMENTS = "/manual-payments";
  public static final String PATH_MANUAL_PAYMENT_ID = PATH_MANUAL_PAYMENTS + "/{manualPaymentId}";
  public static final String PATH_MANUAL_PAYMENT_VALIDATE = PATH_MANUAL_PAYMENT_ID + "/validate";
  public static final String PATH_MANUAL_PAYMENT_REJECT = PATH_MANUAL_PAYMENT_ID + "/reject";
  public static final String PATH_MANUAL_PAYMENT_CORRECT = PATH_MANUAL_PAYMENT_ID + "/correct";
  public static final String PATH_MANUAL_PAYMENT_CANCEL = PATH_MANUAL_PAYMENT_ID + "/cancel";
  public static final String PATH_MANUAL_PAYMENT_EVIDENCES = PATH_MANUAL_PAYMENT_ID + "/evidences";
  public static final String PATH_MANUAL_PAYMENT_CORRECTIONS =
      PATH_MANUAL_PAYMENT_ID + "/corrections";
  public static final String PATH_MANUAL_PAYMENT_HISTORY = PATH_MANUAL_PAYMENT_ID + "/history";
  public static final String PATH_MANUAL_PAYMENT_RECEIPT = PATH_MANUAL_PAYMENT_ID + "/receipt";
  public static final String PATH_REFUNDS = "/refunds";
  public static final String PATH_REFUNDS_ELECTRONIC = PATH_REFUNDS + "/electronic";
  public static final String PATH_REFUNDS_MANUAL = PATH_REFUNDS + "/manual";
  public static final String PATH_REFUND_ID = PATH_REFUNDS + "/{refundId}";
  public static final String PATH_REFUND_CONFIRM = PATH_REFUND_ID + "/confirm";
  public static final String PATH_REFUND_FAIL = PATH_REFUND_ID + "/fail";
  public static final String PATH_REFUND_HISTORY = PATH_REFUND_ID + "/history";
  public static final String PATH_REFUND_EVIDENCES = PATH_REFUND_ID + "/evidences";
  public static final String PATH_ADMIN_RECONCILIATION_RUN = "/admin/reconciliation/run";
  public static final String PATH_ADMIN_RECONCILIATION_IMPORT = "/admin/reconciliation/import";
  public static final String PATH_ADMIN_RECONCILIATION_VERIFY_PENDING =
      "/admin/reconciliation/verify-pending";
  public static final String PATH_ADMIN_RECONCILIATION_ANOMALIES =
      "/admin/reconciliation/anomalies";
  public static final String PATH_ADMIN_RECONCILIATION_ANOMALY_ID =
      PATH_ADMIN_RECONCILIATION_ANOMALIES + "/{anomalyId}";
  public static final String PATH_ADMIN_RECONCILIATION_ANOMALY_RESOLVE =
      PATH_ADMIN_RECONCILIATION_ANOMALY_ID + "/resolve";
}
