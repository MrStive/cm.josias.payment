package cm.josias.payment.domain;

public final class Constants {

  private Constants() {}

  public static final String DEMO = "demo";
  public static final String PATH_DEMOS = "/demos";
  public static final String PATH_DEMO_ID = PATH_DEMOS + "/{demoId}";
  public static final String PATH_AUDIT_LOGS = "/audit-logs";
  public static final String PATH_AUDIT_LOG_ID = PATH_AUDIT_LOGS + "/{auditId}";
  public static final String PATH_ADMIN_AUDIT_LOGS = "/admin/audit-logs";
  public static final String PATH_ADMIN_PROVIDERS = "/admin/providers";
  public static final String PATH_ADMIN_PROVIDER_ID = PATH_ADMIN_PROVIDERS + "/{providerId}";
  public static final String PATH_ADMIN_PROVIDER_ACTIVATION =
      PATH_ADMIN_PROVIDER_ID + "/activation";
  public static final String PATH_PAYMENT_METHODS = "/payment-methods";
}
