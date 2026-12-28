package cm.josias.payment.adapter.outbound;

import cm.josias.payment.application.outbound.ReferenceGenerator;
import java.util.UUID;

public class UuidReferenceGenerator implements ReferenceGenerator {

  @Override
  public String generateForDemo() {
    return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
  }
}
