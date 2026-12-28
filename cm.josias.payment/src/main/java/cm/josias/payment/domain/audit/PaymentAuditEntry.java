package cm.josias.payment.domain.audit;

import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Immutable append-only audit log entry recording a sensitive Payment operation (P09). */
public record PaymentAuditEntry(
    UUID id,
    @Nullable ApplicationId applicationId,
    PaymentEntityType entityType,
    String entityId,
    String action,
    @Nullable String actorReference,
    ActorType actorType,
    @Nullable String previousState,
    @Nullable String newState,
    @Nullable String reason,
    @Nullable String providerReference,
    @Nullable String correlationId,
    @Nullable String details,
    Instant occurredAt) {

  public PaymentAuditEntry {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(entityType, "entityType must not be null");
    Objects.requireNonNull(actorType, "actorType must not be null");
    Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    if (entityId == null || entityId.isBlank()) {
      throw new InvalidDomainValueException("entityId must not be blank");
    }
    if (action == null || action.isBlank()) {
      throw new InvalidDomainValueException("action must not be blank");
    }
  }
}
