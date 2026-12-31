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
}
