package cm.josias.payment.config;

import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public class Scopes {

  public static final String AUDIT_READ = "SCOPE_payment:audit:read";
  public static final String ADMIN_AUDIT_READ = "SCOPE_payment:admin:audit:read";
  public static final String ADMIN_PROVIDER_READ = "SCOPE_payment:admin:provider:read";
  public static final String ADMIN_PROVIDER_WRITE = "SCOPE_payment:admin:provider:write";
  public static final String PAYMENT_METHOD_READ = "SCOPE_payment:method:read";
  public static final String PAYMENT_REQUEST_READ = "SCOPE_payment:request:read";
  public static final String PAYMENT_REQUEST_WRITE = "SCOPE_payment:request:write";
  public static final String ADMIN_PAYMENT_REQUEST_WRITE = "SCOPE_payment:admin:request:write";
  public static final String PAYMENT_TRANSACTION_READ = "SCOPE_payment:transaction:read";
  public static final String PAYMENT_TRANSACTION_WRITE = "SCOPE_payment:transaction:write";
  public static final String PAYMENT_TRANSACTION_VERIFY = "SCOPE_payment:transaction:verify";
  public static final String ADMIN_NOTIFICATION_READ = "SCOPE_payment:admin:notification:read";
  public static final String ADMIN_NOTIFICATION_WRITE = "SCOPE_payment:admin:notification:write";
  public static final String MANUAL_PAYMENT_READ = "SCOPE_payment:manual:read";
  public static final String MANUAL_PAYMENT_WRITE = "SCOPE_payment:manual:write";
  public static final String MANUAL_PAYMENT_VALIDATE = "SCOPE_payment:manual:validate";
  public static final String REFUND_READ = "SCOPE_payment:refund:read";
  public static final String REFUND_WRITE = "SCOPE_payment:refund:write";
  public static final String ADMIN_RECONCILIATION_READ = "SCOPE_payment:admin:reconciliation:read";
  public static final String ADMIN_RECONCILIATION_WRITE =
      "SCOPE_payment:admin:reconciliation:write";
  public static final String ADMIN_OBSERVABILITY_READ = "SCOPE_payment:admin:observability:read";
}
