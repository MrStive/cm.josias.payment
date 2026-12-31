package cm.josias.payment.application.views;

import java.util.List;
import java.util.UUID;

public record ReconciliationRunSummaryView(
    String providerCode,
    String source,
    int checkedInternalCount,
    int checkedProviderCount,
    int anomaliesDetected,
    List<UUID> anomalyIds) {}
