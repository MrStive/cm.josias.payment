package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import cm.josias.payment.domain.reconciliation.ReconciliationSource;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure comparison engine detecting all reconciliation discrepancies listed in §10.3 without
 * mutating any internal financial transaction.
 */
final class ReconciliationEngine {

  private ReconciliationEngine() {}

  static List<ReconciliationAnomaly> reconcile(
      ProviderCode providerCode,
      ProviderEnvironment environment,
      ReconciliationSource source,
      List<PaymentTransaction> internalTransactions,
      List<StatementEntry> providerEntries,
      Instant detectedAt) {
    Map<String, PaymentTransaction> byProviderId = new HashMap<>();
    Map<String, PaymentTransaction> byInternalRef = new HashMap<>();
    for (PaymentTransaction tx : internalTransactions) {
      byInternalRef.put(tx.getInternalReference(), tx);
      if (tx.getProviderTransactionId() != null && !tx.getProviderTransactionId().isBlank()) {
        byProviderId.put(tx.getProviderTransactionId(), tx);
      }
    }

    Set<String> seenProviderKeys = new HashSet<>();
    Set<UUID> matchedInternalIds = new HashSet<>();
    List<ReconciliationAnomaly> anomalies = new ArrayList<>();

    for (StatementEntry entry : providerEntries) {
      String dedupKey = dedupKey(entry);
      if (dedupKey != null && !seenProviderKeys.add(dedupKey)) {
        anomalies.add(
            ReconciliationAnomaly.detect(
                ReconciliationAnomalyId.of(UUID.randomUUID()),
                providerCode,
                environment,
                null,
                null,
                entry.internalReference(),
                entry.providerTransactionId(),
                AnomalyType.DUPLICATE_PROVIDER_RECORD,
                source,
                null,
                entry.amount(),
                null,
                entry.status().name(),
                "duplicate record in provider statement for key " + dedupKey,
                detectedAt));
        continue;
      }

      PaymentTransaction matched = matchInternal(entry, byProviderId, byInternalRef);
      if (matched == null) {
        AnomalyType type =
            entry.status() == NormalizedTransactionStatus.SUCCEEDED
                ? AnomalyType.MISSING_IN_PAYMENT
                : AnomalyType.UNKNOWN_REFERENCE;
        anomalies.add(
            ReconciliationAnomaly.detect(
                ReconciliationAnomalyId.of(UUID.randomUUID()),
                providerCode,
                environment,
                null,
                null,
                entry.internalReference(),
                entry.providerTransactionId(),
                type,
                source,
                null,
                entry.amount(),
                null,
                entry.status().name(),
                type == AnomalyType.MISSING_IN_PAYMENT
                    ? "confirmed at provider but absent from Payment"
                    : "unrecognized provider reference",
                detectedAt));
        continue;
      }

      matchedInternalIds.add(matched.getId().value());

      if (entry.amount() != null) {
        if (!entry.amount().currency().equals(matched.getAmount().currency())) {
          anomalies.add(
              ReconciliationAnomaly.detect(
                  ReconciliationAnomalyId.of(UUID.randomUUID()),
                  providerCode,
                  environment,
                  matched.getApplicationId(),
                  matched.getId(),
                  matched.getInternalReference(),
                  entry.providerTransactionId(),
                  AnomalyType.CURRENCY_MISMATCH,
                  source,
                  matched.getAmount(),
                  entry.amount(),
                  matched.getStatus().name(),
                  entry.status().name(),
                  "currency mismatch between Payment and provider",
                  detectedAt));
        } else if (!entry.amount().equalsAmount(matched.getAmount())) {
          anomalies.add(
              ReconciliationAnomaly.detect(
                  ReconciliationAnomalyId.of(UUID.randomUUID()),
                  providerCode,
                  environment,
                  matched.getApplicationId(),
                  matched.getId(),
                  matched.getInternalReference(),
                  entry.providerTransactionId(),
                  AnomalyType.AMOUNT_MISMATCH,
                  source,
                  matched.getAmount(),
                  entry.amount(),
                  matched.getStatus().name(),
                  entry.status().name(),
                  "amount mismatch between Payment and provider",
                  detectedAt));
        }
      }

      if ((matched.getStatus() == TransactionStatus.PENDING
              || matched.getStatus() == TransactionStatus.INITIATED)
          && entry.status() == NormalizedTransactionStatus.SUCCEEDED) {
        anomalies.add(
            ReconciliationAnomaly.detect(
                ReconciliationAnomalyId.of(UUID.randomUUID()),
                providerCode,
                environment,
                matched.getApplicationId(),
                matched.getId(),
                matched.getInternalReference(),
                entry.providerTransactionId(),
                AnomalyType.PENDING_IN_PAYMENT_SUCCEEDED_AT_PROVIDER,
                source,
                matched.getAmount(),
                entry.amount(),
                matched.getStatus().name(),
                entry.status().name(),
                "transaction is pending in Payment but succeeded at provider",
                detectedAt));
      } else if ((matched.getStatus() == TransactionStatus.SUCCEEDED
              && entry.status() == NormalizedTransactionStatus.FAILED)
          || (matched.getStatus() == TransactionStatus.FAILED
              && entry.status() == NormalizedTransactionStatus.SUCCEEDED)) {
        anomalies.add(
            ReconciliationAnomaly.detect(
                ReconciliationAnomalyId.of(UUID.randomUUID()),
                providerCode,
                environment,
                matched.getApplicationId(),
                matched.getId(),
                matched.getInternalReference(),
                entry.providerTransactionId(),
                AnomalyType.STATUS_MISMATCH,
                source,
                matched.getAmount(),
                entry.amount(),
                matched.getStatus().name(),
                entry.status().name(),
                "terminal status conflict between Payment and provider",
                detectedAt));
      }
    }

    for (PaymentTransaction tx : internalTransactions) {
      if (tx.getStatus() == TransactionStatus.SUCCEEDED
          && !matchedInternalIds.contains(tx.getId().value())) {
        anomalies.add(
            ReconciliationAnomaly.detect(
                ReconciliationAnomalyId.of(UUID.randomUUID()),
                providerCode,
                environment,
                tx.getApplicationId(),
                tx.getId(),
                tx.getInternalReference(),
                tx.getProviderTransactionId(),
                AnomalyType.MISSING_AT_PROVIDER,
                source,
                tx.getAmount(),
                null,
                tx.getStatus().name(),
                null,
                "SUCCEEDED in Payment but absent from provider records",
                detectedAt));
      }
    }

    return anomalies;
  }

  private static String dedupKey(StatementEntry entry) {
    if (entry.providerTransactionId() != null && !entry.providerTransactionId().isBlank()) {
      return "PID:" + entry.providerTransactionId().trim();
    }
    if (entry.internalReference() != null && !entry.internalReference().isBlank()) {
      return "REF:" + entry.internalReference().trim();
    }
    return null;
  }

  private static PaymentTransaction matchInternal(
      StatementEntry entry,
      Map<String, PaymentTransaction> byProviderId,
      Map<String, PaymentTransaction> byInternalRef) {
    if (entry.providerTransactionId() != null && !entry.providerTransactionId().isBlank()) {
      PaymentTransaction hit = byProviderId.get(entry.providerTransactionId().trim());
      if (hit != null) {
        return hit;
      }
    }
    if (entry.internalReference() != null && !entry.internalReference().isBlank()) {
      return byInternalRef.get(entry.internalReference().trim());
    }
    return null;
  }
}
