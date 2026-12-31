package cm.josias.payment.domain.manual;

import java.util.Objects;
import java.util.UUID;

public record ManualPaymentId(UUID value) {

  public ManualPaymentId {
    Objects.requireNonNull(value, "manualPaymentId must not be null");
  }

  public static ManualPaymentId of(UUID value) {
    return new ManualPaymentId(value);
  }
}
