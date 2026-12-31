package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.reconciliation.AnomalyResolutionStatus;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public class ListReconciliationAnomaliesUseCase {

  private final ReconciliationAnomalyRepository anomalyRepository;

  public ListReconciliationAnomaliesUseCase(ReconciliationAnomalyRepository anomalyRepository) {
    this.anomalyRepository = Objects.requireNonNull(anomalyRepository, "anomalyRepository");
  }

  public List<ReconciliationAnomalyView> execute(
      @Nullable String rawProviderCode,
      @Nullable String rawAnomalyType,
      @Nullable String rawResolutionStatus,
      int page,
      int size) {
    ProviderCode providerCode =
        rawProviderCode == null || rawProviderCode.isBlank()
            ? null
            : ProviderCode.of(rawProviderCode);
    AnomalyType anomalyType = ReconciliationMapping.parseOptionalAnomalyType(rawAnomalyType);
    AnomalyResolutionStatus resolutionStatus =
        ReconciliationMapping.parseOptionalResolutionStatus(rawResolutionStatus);
    return anomalyRepository.findAll(
        providerCode, anomalyType, resolutionStatus, PageSpec.of(page, size));
  }
}
