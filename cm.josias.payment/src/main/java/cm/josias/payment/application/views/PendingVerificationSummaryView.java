package cm.josias.payment.application.views;

public record PendingVerificationSummaryView(
    int checkedCount,
    int succeededCount,
    int failedCount,
    int stillPendingCount,
    int anomaliesDetected) {}
