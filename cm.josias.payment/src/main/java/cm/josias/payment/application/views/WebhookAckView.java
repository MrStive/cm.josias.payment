package cm.josias.payment.application.views;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record WebhookAckView(
    UUID notificationId,
    String providerCode,
    String status,
    @Nullable UUID transactionId,
    Instant receivedAt) {}
