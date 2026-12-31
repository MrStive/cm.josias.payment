package cm.josias.payment.adapter.outbound;

import cm.josias.payment.application.outbound.ReferenceGenerator;
import java.util.UUID;

public class UuidReferenceGenerator implements ReferenceGenerator {

  @Override
  public String generateTransactionReference() {
    return "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
  }
}
