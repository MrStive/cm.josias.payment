package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.OpaqueReference;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable append-only record of a traced correction applied to a manual payment (P05). */
public record ManualPaymentCorrection(
    UUID id,
    ManualPaymentId manualPaymentId,
    ApplicationId applicationId,
    String reason,
    String correctedBy,
    String previousValues,
    String newValues,
    Instant correctedAt) {

  public ManualPaymentCorrection {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(manualPaymentId, "manualPaymentId must not be null");
    Objects.requireNonNull(applicationId, "applicationId must not be null");
    reason = OpaqueReference.required("reason", reason, 1000).value();
    correctedBy = OpaqueReference.required("correctedBy", correctedBy, 255).value();
    Objects.requireNonNull(previousValues, "previousValues must not be null");
    Objects.requireNonNull(newValues, "newValues must not be null");
    Objects.requireNonNull(correctedAt, "correctedAt must not be null");
  }
}
