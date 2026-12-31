package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.reconciliation.AnomalyResolutionStatus;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface ReconciliationAnomalyRepository {

  void insert(ReconciliationAnomaly anomaly);

  void update(ReconciliationAnomaly anomaly);

  Optional<ReconciliationAnomaly> findById(ReconciliationAnomalyId id);

  ReconciliationAnomaly load(ReconciliationAnomalyId id);

  List<ReconciliationAnomalyView> findAll(
      @Nullable ProviderCode providerCode,
      @Nullable AnomalyType anomalyType,
      @Nullable AnomalyResolutionStatus resolutionStatus,
      PageSpec page);
}
