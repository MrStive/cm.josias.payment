package cm.josias.payment.domain.transaction;

import java.util.Objects;
import java.util.UUID;

public record PaymentTransactionId(UUID value) {

  public PaymentTransactionId {
    Objects.requireNonNull(value, "paymentTransactionId must not be null");
  }

  public static PaymentTransactionId of(UUID value) {
    return new PaymentTransactionId(value);
  }
}
