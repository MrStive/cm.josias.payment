package cm.josias.payment.domain.reconciliation;

import java.util.Objects;
import java.util.UUID;

public record ReconciliationAnomalyId(UUID value) {

  public ReconciliationAnomalyId {
    Objects.requireNonNull(value, "anomalyId must not be null");
  }

  public static ReconciliationAnomalyId of(UUID value) {
    return new ReconciliationAnomalyId(value);
  }
}
