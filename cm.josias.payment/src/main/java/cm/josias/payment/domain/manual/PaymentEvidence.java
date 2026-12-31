package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.OpaqueReference;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable reference to an external evidence document attached to a payment operation (P05). */
public record PaymentEvidence(
    UUID id,
    ApplicationId applicationId,
    PaymentEntityType entityType,
    String entityId,
    String fileReference,
    String fileType,
    String uploadedBy,
    Instant uploadedAt) {

  public PaymentEvidence {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(applicationId, "applicationId must not be null");
    Objects.requireNonNull(entityType, "entityType must not be null");
    entityId = OpaqueReference.required("entityId", entityId, 100).value();
    fileReference = OpaqueReference.required("fileReference", fileReference, 500).value();
    fileType = OpaqueReference.required("fileType", fileType, 100).value();
    uploadedBy = OpaqueReference.required("uploadedBy", uploadedBy, 255).value();
    Objects.requireNonNull(uploadedAt, "uploadedAt must not be null");
  }
}
