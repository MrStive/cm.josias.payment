package cm.josias.payment.application.views;

import java.time.Instant;
import java.util.UUID;

public record PaymentEvidenceView(
    UUID id,
    String applicationId,
    String entityType,
    String entityId,
    String fileReference,
    String fileType,
    String uploadedBy,
    Instant uploadedAt) {}
