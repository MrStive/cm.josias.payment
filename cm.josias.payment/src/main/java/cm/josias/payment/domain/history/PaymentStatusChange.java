package cm.josias.payment.domain.history;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Immutable append-only state transition record for Payment lifecycle auditing (P04 / §6.4). */
public record PaymentStatusChange(
    UUID id,
    @Nullable ApplicationId applicationId,
    PaymentEntityType entityType,
    String entityId,
    @Nullable String previousStatus,
    String newStatus,
    String source,
    @Nullable String notificationReference,
    @Nullable String reason,
    @Nullable String actorReference,
    Instant changedAt) {

  public PaymentStatusChange {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(entityType, "entityType must not be null");
    Objects.requireNonNull(changedAt, "changedAt must not be null");
    if (entityId == null || entityId.isBlank()) {
      throw new InvalidDomainValueException("entityId must not be blank");
    }
    if (newStatus == null || newStatus.isBlank()) {
      throw new InvalidDomainValueException("newStatus must not be blank");
    }
    if (source == null || source.isBlank()) {
      throw new InvalidDomainValueException("source must not be blank");
    }
  }
}
