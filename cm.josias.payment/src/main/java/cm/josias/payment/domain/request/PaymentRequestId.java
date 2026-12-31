package cm.josias.payment.domain.request;

import java.util.Objects;
import java.util.UUID;

public record PaymentRequestId(UUID value) {

  public PaymentRequestId {
    Objects.requireNonNull(value, "paymentRequestId must not be null");
  }

  public static PaymentRequestId of(UUID value) {
    return new PaymentRequestId(value);
  }

  public static PaymentRequestId fromString(String raw) {
    return new PaymentRequestId(UUID.fromString(raw));
  }
}
