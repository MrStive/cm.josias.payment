package cm.josias.payment.domain.refund;

import java.util.Objects;
import java.util.UUID;

public record RefundId(UUID value) {

  public RefundId {
    Objects.requireNonNull(value, "refundId must not be null");
  }

  public static RefundId of(UUID value) {
    return new RefundId(value);
  }
}
