package cm.josias.payment.application.views;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Read projection of an immutable audit log entry. */
public record AuditLogView(
    UUID id,
    @Nullable String applicationId,
    String entityType,
    String entityId,
    String action,
    @Nullable String actorReference,
    String actorType,
    @Nullable String previousState,
    @Nullable String newState,
    @Nullable String reason,
    @Nullable String providerReference,
    @Nullable String correlationId,
    @Nullable String details,
    Instant occurredAt) {}
