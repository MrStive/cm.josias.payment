package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderStatementQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.views.ReconciliationRunSummaryView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderNotFoundException;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationSource;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Runs global reconciliation via provider listing API (outside DB TX) or normalized JSON/CSV
 * statement import (P08). Records discrepancies without modifying transactions automatically.
 */
public class ReconcileProviderTransactionsUseCase {

  private static final ApplicationId SYSTEM_APPLICATION_ID = ApplicationId.of("SYSTEM");

  private final PaymentProviderRepository providerRepository;
  private final PaymentTransactionRepository transactionRepository;
  private final ReconciliationAnomalyRepository anomalyRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final PaymentAuditLogger auditLogger;
  private final TransactionRunner transactionRunner;
  private final ProviderEnvironment activeEnvironment;
  private final Clock clock;

  public ReconcileProviderTransactionsUseCase(
      PaymentProviderRepository providerRepository,
      PaymentTransactionRepository transactionRepository,
      ReconciliationAnomalyRepository anomalyRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentAuditLogger auditLogger,
      TransactionRunner transactionRunner,
      ProviderEnvironment activeEnvironment,
      Clock clock) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.anomalyRepository = Objects.requireNonNull(anomalyRepository, "anomalyRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    this.activeEnvironment = Objects.requireNonNull(activeEnvironment, "activeEnvironment");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public ReconciliationRunSummaryView runFromProviderApi(RunApiCommand command) {
    Objects.requireNonNull(command, "command must not be null");
    ProviderCode providerCode = ProviderCode.of(command.providerCode());
    LocalDate from = ReconciliationMapping.parseLocalDate("from", command.from());
    LocalDate to = ReconciliationMapping.parseLocalDate("to", command.to());
    if (to.isBefore(from)) {
      throw new InvalidDomainValueException("to must not be before from");
    }
    CurrencyCode currency =
        command.currency() == null || command.currency().isBlank()
            ? null
            : CurrencyCode.of(command.currency());

    ProviderConnectionConfig config =
        transactionRunner.executeInTransaction(
            () -> {
              PaymentProvider provider =
                  providerRepository
                      .findByCodeAndEnvironment(providerCode, activeEnvironment)
                      .orElseThrow(PaymentProviderNotFoundException::new);
              return new ProviderConnectionConfig(
                  provider.getCode(),
                  provider.getEnvironment(),
                  provider.getBaseUrl(),
                  provider.getConfigurationReference(),
                  provider.isSupportsRefund(),
                  provider.isSupportsStatusCheck(),
                  provider.isSupportsSubaccountSplit());
            });

    // Remote listing call strictly OUTSIDE any database transaction.
    PaymentProviderGateway gateway = gatewayRegistry.resolve(providerCode);
    List<ProviderStatusResult> providerResults =
        gateway.listTransactions(config, new ProviderStatementQuery(from, to, currency, null, 1));
    List<StatementEntry> entries =
        providerResults.stream()
            .map(
                r ->
                    new StatementEntry(
                        r.providerTransactionId(),
                        r.internalReference(),
                        r.confirmedAmount(),
                        r.status()))
            .toList();

    return persistReconciliation(
        providerCode, config.environment(), ReconciliationSource.PROVIDER_API, from, to, entries);
  }

  public ReconciliationRunSummaryView runFromStatementImport(ImportCommand command) {
    Objects.requireNonNull(command, "command must not be null");
    ProviderCode providerCode = ProviderCode.of(command.providerCode());
    LocalDate from = ReconciliationMapping.parseLocalDate("from", command.from());
    LocalDate to = ReconciliationMapping.parseLocalDate("to", command.to());
    if (to.isBefore(from)) {
      throw new InvalidDomainValueException("to must not be before from");
    }

    List<StatementEntry> entries = new ArrayList<>();
    if (command.entries() != null) {
      for (EntryInput in : command.entries()) {
        Money amount = parseMoney(in.amount(), in.currency());
        entries.add(
            new StatementEntry(
                in.providerTransactionId(),
                in.internalReference(),
                amount,
                parseStatus(in.status())));
      }
    }
    if (command.csvContent() != null && !command.csvContent().isBlank()) {
      entries.addAll(parseCsv(command.csvContent()));
    }
    if (entries.isEmpty()) {
      throw new InvalidDomainValueException("statement import must contain at least one entry");
    }

    return persistReconciliation(
        providerCode, activeEnvironment, ReconciliationSource.STATEMENT_IMPORT, from, to, entries);
  }

  private ReconciliationRunSummaryView persistReconciliation(
      ProviderCode providerCode,
      ProviderEnvironment environment,
      ReconciliationSource source,
      LocalDate from,
      LocalDate to,
      List<StatementEntry> entries) {
    Instant fromInstant = from.atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant toExclusive = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          List<PaymentTransaction> internal =
              transactionRepository.findByProviderAndInitiatedBetween(
                  providerCode, fromInstant, toExclusive);
          List<ReconciliationAnomaly> anomalies =
              ReconciliationEngine.reconcile(
                  providerCode, environment, source, internal, entries, now);
          List<UUID> anomalyIds = new ArrayList<>();
          for (ReconciliationAnomaly anomaly : anomalies) {
            anomalyRepository.insert(anomaly);
            anomalyIds.add(anomaly.getId().value());
          }
          auditLogger.log(
              new PaymentAuditEntry(
                  UUID.randomUUID(),
                  SYSTEM_APPLICATION_ID,
                  PaymentEntityType.RECONCILIATION_ANOMALY,
                  providerCode.value(),
                  "RECONCILIATION_RUN_COMPLETED",
                  "SYSTEM",
                  ActorType.TECHNICAL_ADMIN,
                  null,
                  null,
                  "source=" + source.name(),
                  null,
                  null,
                  "internal="
                      + internal.size()
                      + ",provider="
                      + entries.size()
                      + ",anomalies="
                      + anomalies.size(),
                  now));
          return new ReconciliationRunSummaryView(
              providerCode.value(),
              source.name(),
              internal.size(),
              entries.size(),
              anomalies.size(),
              anomalyIds);
        });
  }

  private static List<StatementEntry> parseCsv(String csvContent) {
    List<StatementEntry> result = new ArrayList<>();
    String[] lines = csvContent.split("\\r?\\n");
    for (int i = 0; i < lines.length; i++) {
      String line = lines[i].trim();
      if (line.isEmpty()) {
        continue;
      }
      if (i == 0 && line.toLowerCase(Locale.ROOT).contains("provider_transaction_id")) {
        continue;
      }
      String[] parts = line.split(",", -1);
      if (parts.length < 5) {
        throw new InvalidDomainValueException(
            "CSV line "
                + (i + 1)
                + " must have 5 columns:"
                + " provider_transaction_id,internal_reference,amount,currency,status");
      }
      String providerTxId = parts[0].trim().isEmpty() ? null : parts[0].trim();
      String internalRef = parts[1].trim().isEmpty() ? null : parts[1].trim();
      BigDecimal rawAmount = parts[2].trim().isEmpty() ? null : parseBigDecimal(parts[2].trim());
      String rawCurrency = parts[3].trim().isEmpty() ? null : parts[3].trim();
      NormalizedTransactionStatus status = parseStatus(parts[4].trim());
      result.add(
          new StatementEntry(
              providerTxId, internalRef, parseMoney(rawAmount, rawCurrency), status));
    }
    return result;
  }

  @Nullable
  private static BigDecimal parseBigDecimal(String raw) {
    try {
      return new BigDecimal(raw);
    } catch (NumberFormatException ex) {
      throw new InvalidDomainValueException("invalid numeric amount in CSV: " + raw);
    }
  }

  @Nullable
  private static Money parseMoney(@Nullable BigDecimal amount, @Nullable String currency) {
    if (amount == null || currency == null || currency.isBlank()) {
      return null;
    }
    return Money.nonNegative(amount, CurrencyCode.of(currency));
  }

  private static NormalizedTransactionStatus parseStatus(String raw) {
    if (raw == null || raw.isBlank()) {
      return NormalizedTransactionStatus.UNCERTAIN;
    }
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "succeeded", "successful", "completed" -> NormalizedTransactionStatus.SUCCEEDED;
      case "failed" -> NormalizedTransactionStatus.FAILED;
      case "pending" -> NormalizedTransactionStatus.PENDING;
      default -> NormalizedTransactionStatus.UNCERTAIN;
    };
  }

  public record RunApiCommand(
      String providerCode, String from, String to, @Nullable String currency) {}

  public record EntryInput(
      @Nullable String providerTransactionId,
      @Nullable String internalReference,
      @Nullable BigDecimal amount,
      @Nullable String currency,
      String status) {}

  public record ImportCommand(
      String providerCode,
      String from,
      String to,
      @Nullable List<EntryInput> entries,
      @Nullable String csvContent) {}
}
