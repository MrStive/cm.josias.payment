package cm.josias.payment.application.views;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Read projection of an immutable entity state transition. */
public record StatusHistoryView(
    UUID id,
    @Nullable String applicationId,
    String entityType,
    String entityId,
    @Nullable String previousStatus,
    String newStatus,
    String source,
    @Nullable String notificationReference,
    @Nullable String reason,
    @Nullable String actorReference,
    Instant changedAt) {}
