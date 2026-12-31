package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import java.util.Objects;
import java.util.UUID;

public class GetReconciliationAnomalyByIdUseCase {

  private final ReconciliationAnomalyRepository anomalyRepository;

  public GetReconciliationAnomalyByIdUseCase(ReconciliationAnomalyRepository anomalyRepository) {
    this.anomalyRepository = Objects.requireNonNull(anomalyRepository, "anomalyRepository");
  }

  public ReconciliationAnomalyView execute(UUID anomalyId) {
    Objects.requireNonNull(anomalyId, "anomalyId must not be null");
    return ReconciliationMapping.toView(
        anomalyRepository.load(ReconciliationAnomalyId.of(anomalyId)));
  }
}
