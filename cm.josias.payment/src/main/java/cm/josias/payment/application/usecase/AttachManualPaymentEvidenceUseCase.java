package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.views.PaymentEvidenceView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.PaymentEvidence;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@TransactionalUseCase
public class AttachManualPaymentEvidenceUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final PaymentEvidenceRepository evidenceRepository;
  private final PaymentAuditLogger auditLogger;
  private final Clock clock;

  public AttachManualPaymentEvidenceUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentEvidenceRepository evidenceRepository,
      PaymentAuditLogger auditLogger,
      Clock clock) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.evidenceRepository = Objects.requireNonNull(evidenceRepository, "evidenceRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public PaymentEvidenceView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    ManualPayment payment =
        manualPaymentRepository.loadForApplication(
            ManualPaymentId.of(command.manualPaymentId()), applicationId);
    Instant now = clock.instant();
    PaymentEvidence evidence =
        new PaymentEvidence(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            command.fileReference(),
            command.fileType(),
            command.uploadedBy(),
            now);
    evidenceRepository.append(evidence);
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            "MANUAL_PAYMENT_EVIDENCE_ATTACHED",
            evidence.uploadedBy(),
            ActorType.CLIENT_APPLICATION,
            payment.getStatus().name(),
            payment.getStatus().name(),
            null,
            null,
            null,
            "evidenceId=" + evidence.id() + ",fileType=" + evidence.fileType(),
            now));
    return new PaymentEvidenceView(
        evidence.id(),
        evidence.applicationId().value(),
        evidence.entityType().name(),
        evidence.entityId(),
        evidence.fileReference(),
        evidence.fileType(),
        evidence.uploadedBy(),
        evidence.uploadedAt());
  }

  public record Command(
      UUID manualPaymentId, String fileReference, String fileType, String uploadedBy) {}
}
