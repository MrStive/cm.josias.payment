package cm.josias.payment.domain.provider;

import java.util.Objects;
import java.util.UUID;

public record PaymentProviderId(UUID value) {

  public PaymentProviderId {
    Objects.requireNonNull(value, "provider id must not be null");
  }

  public static PaymentProviderId of(UUID value) {
    return new PaymentProviderId(value);
  }
}
