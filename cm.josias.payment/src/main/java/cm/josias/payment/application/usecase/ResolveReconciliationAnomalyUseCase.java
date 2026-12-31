package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.reconciliation.AnomalyResolutionStatus;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@TransactionalUseCase
public class ResolveReconciliationAnomalyUseCase {

  private static final ApplicationId SYSTEM_APPLICATION_ID = ApplicationId.of("SYSTEM");

  private final ReconciliationAnomalyRepository anomalyRepository;
  private final PaymentAuditLogger auditLogger;
  private final Clock clock;

  public ResolveReconciliationAnomalyUseCase(
      ReconciliationAnomalyRepository anomalyRepository,
      PaymentAuditLogger auditLogger,
      Clock clock) {
    this.anomalyRepository = Objects.requireNonNull(anomalyRepository, "anomalyRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public ReconciliationAnomalyView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ReconciliationAnomaly anomaly =
        anomalyRepository.load(ReconciliationAnomalyId.of(command.anomalyId()));
    AnomalyResolutionStatus prev = anomaly.getResolutionStatus();
    Instant now = clock.instant();
    String action =
        command.action() == null ? "" : command.action().trim().toUpperCase(Locale.ROOT);
    switch (action) {
      case "IN_REVIEW" -> anomaly.markInReview(command.actor(), command.notes(), now);
      case "RESOLVED" -> anomaly.resolve(command.actor(), command.notes(), now);
      case "DISMISSED" -> anomaly.dismiss(command.actor(), command.notes(), now);
      default ->
          throw new InvalidDomainValueException("action must be IN_REVIEW, RESOLVED or DISMISSED");
    }
    anomalyRepository.update(anomaly);
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            anomaly.getApplicationId() == null ? SYSTEM_APPLICATION_ID : anomaly.getApplicationId(),
            PaymentEntityType.RECONCILIATION_ANOMALY,
            anomaly.getId().value().toString(),
            "RECONCILIATION_ANOMALY_" + action,
            command.actor(),
            ActorType.TECHNICAL_ADMIN,
            prev.name(),
            anomaly.getResolutionStatus().name(),
            command.notes(),
            anomaly.getProviderTransactionId(),
            null,
            "type=" + anomaly.getAnomalyType().name(),
            now));
    return ReconciliationMapping.toView(anomaly);
  }

  public record Command(UUID anomalyId, String action, String actor, String notes) {}
}
