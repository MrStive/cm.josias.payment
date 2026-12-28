package cm.josias.payment.config;

import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public class Scopes {

  public static final String DEMO_READ = "SCOPE_demo:read";
  public static final String DEMO_WRITE = "SCOPE_demo:write";
  public static final String AUDIT_READ = "SCOPE_payment:audit:read";
  public static final String ADMIN_AUDIT_READ = "SCOPE_payment:admin:audit:read";
  public static final String ADMIN_PROVIDER_READ = "SCOPE_payment:admin:provider:read";
  public static final String ADMIN_PROVIDER_WRITE = "SCOPE_payment:admin:provider:write";
  public static final String PAYMENT_METHOD_READ = "SCOPE_payment:method:read";
}
