package cm.josias.payment.adapter.observability;

import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.config.PaymentProperties;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Exposes bounded, cached operational gauges for Payment (§15.4): pending and uncertain
 * transactions, failed transactions, outbox backlog/DLQ, inbox/notification quarantine, open
 * reconciliation anomalies, and per-provider circuit breaker availability.
 */
@Slf4j
@Component
public class PaymentOperationalMetrics {

  private static final String SNAPSHOT_SQL =
      """
      SELECT
        (SELECT COUNT(*) FROM t_payment_transaction WHERE c_deleted = false AND c_status = 'PENDING') AS pending_tx,
        (SELECT COUNT(*) FROM t_payment_transaction WHERE c_deleted = false AND c_status = 'PENDING' AND c_uncertain = true) AS pending_uncertain_tx,
        (SELECT COUNT(*) FROM t_payment_transaction WHERE c_deleted = false AND c_status = 'FAILED') AS failed_tx,
        (SELECT COUNT(*) FROM t_domain_event_outbox WHERE c_dead_lettered_at IS NULL) AS outbox_pending,
        (SELECT COUNT(*) FROM t_domain_event_outbox WHERE c_dead_lettered_at IS NOT NULL) AS outbox_dlq,
        (SELECT COUNT(*) FROM t_inbox_event WHERE c_status = 'QUARANTINED') AS inbox_quarantined,
        (SELECT COUNT(*) FROM t_payment_notification WHERE c_status = 'FAILED') AS notif_failed,
        (SELECT COUNT(*) FROM t_payment_notification WHERE c_status = 'QUARANTINED') AS notif_quarantined,
        (SELECT COUNT(*) FROM t_reconciliation_anomaly WHERE c_resolution_status IN ('OPEN', 'IN_REVIEW')) AS recon_open
      """;

  private final Supplier<OperationalSnapshot> snapshotSupplier;
  private final Duration cacheTtl;
  private final Clock clock;
  private OperationalSnapshot cachedSnapshot = OperationalSnapshot.ZERO;
  private Instant lastRefreshedAt;

  @Autowired
  public PaymentOperationalMetrics(
      MeterRegistry meterRegistry,
      JdbcClient jdbcClient,
      List<PaymentProviderGateway> gateways,
      CircuitBreakerRegistry circuitBreakerRegistry,
      PaymentProperties properties) {
    this(
        meterRegistry,
        () -> loadSnapshot(jdbcClient),
        gateways,
        circuitBreakerRegistry,
        properties.getObservability().getMetricsCacheSeconds(),
        Clock.systemUTC());
  }

  PaymentOperationalMetrics(
      MeterRegistry meterRegistry,
      Supplier<OperationalSnapshot> snapshotSupplier,
      List<PaymentProviderGateway> gateways,
      CircuitBreakerRegistry circuitBreakerRegistry,
      long cacheTtlSeconds,
      Clock clock) {
    this.snapshotSupplier = snapshotSupplier;
    this.cacheTtl = Duration.ofSeconds(Math.max(0L, cacheTtlSeconds));
    this.clock = clock;

    registerGauge(
        meterRegistry,
        "payment.transactions.pending",
        "Active electronic transactions currently in PENDING state",
        s -> s.pendingTransactions());
    registerGauge(
        meterRegistry,
        "payment.transactions.pending.uncertain",
        "Active PENDING electronic transactions marked uncertain (require verification)",
        s -> s.pendingUncertainTransactions());
    registerGauge(
        meterRegistry,
        "payment.transactions.failed",
        "Active electronic transactions in FAILED state",
        s -> s.failedTransactions());
    registerGauge(
        meterRegistry,
        "payment.outbox.pending",
        "Domain events waiting for relay in t_domain_event_outbox",
        s -> s.outboxPending());
    registerGauge(
        meterRegistry,
        "payment.outbox.dead_lettered",
        "Domain events in dead-letter state in t_domain_event_outbox",
        s -> s.outboxDeadLettered());
    registerGauge(
        meterRegistry,
        "payment.inbox.quarantined",
        "Inbound Kafka events quarantined in t_inbox_event",
        s -> s.inboxQuarantined());
    registerGauge(
        meterRegistry,
        "payment.notifications.failed",
        "Provider webhook notifications in FAILED state",
        s -> s.notificationsFailed());
    registerGauge(
        meterRegistry,
        "payment.notifications.quarantined",
        "Provider webhook notifications in QUARANTINED state",
        s -> s.notificationsQuarantined());
    registerGauge(
        meterRegistry,
        "payment.reconciliation.anomalies.open",
        "Reconciliation anomalies currently OPEN or IN_REVIEW",
        s -> s.openReconciliationAnomalies());

    Set<String> providerCodes = new TreeSet<>();
    for (PaymentProviderGateway gateway : gateways) {
      providerCodes.add(gateway.supportedProviderCode().toUpperCase(Locale.ROOT));
    }
    for (String providerCode : providerCodes) {
      Gauge.builder(
              "payment.provider.available",
              circuitBreakerRegistry,
              registry -> isOperational(registry, providerCode) ? 1.0 : 0.0)
          .description("Provider circuit breaker availability (1 = operational, 0 = open)")
          .tag("provider", providerCode)
          .register(meterRegistry);
    }
  }

  private void registerGauge(
      MeterRegistry meterRegistry,
      String name,
      String description,
      ToDoubleFunction<OperationalSnapshot> extractor) {
    Gauge.builder(name, this, metrics -> extractor.applyAsDouble(metrics.currentSnapshot()))
        .description(description)
        .register(meterRegistry);
  }

  private synchronized OperationalSnapshot currentSnapshot() {
    Instant now = clock.instant();
    if (lastRefreshedAt != null && Duration.between(lastRefreshedAt, now).compareTo(cacheTtl) < 0) {
      return cachedSnapshot;
    }
    try {
      cachedSnapshot = snapshotSupplier.get();
      lastRefreshedAt = now;
    } catch (RuntimeException exception) {
      log.warn(
          "Unable to refresh payment operational metrics snapshot: {}",
          exception.getClass().getSimpleName());
    }
    return cachedSnapshot;
  }

  private static boolean isOperational(CircuitBreakerRegistry registry, String providerCode) {
    CircuitBreaker.State state = registry.circuitBreaker(providerCode).getState();
    return state != CircuitBreaker.State.OPEN && state != CircuitBreaker.State.FORCED_OPEN;
  }

  private static OperationalSnapshot loadSnapshot(JdbcClient jdbcClient) {
    return jdbcClient
        .sql(SNAPSHOT_SQL)
        .query(
            (rs, rowNum) ->
                new OperationalSnapshot(
                    rs.getLong("pending_tx"),
                    rs.getLong("pending_uncertain_tx"),
                    rs.getLong("failed_tx"),
                    rs.getLong("outbox_pending"),
                    rs.getLong("outbox_dlq"),
                    rs.getLong("inbox_quarantined"),
                    rs.getLong("notif_failed"),
                    rs.getLong("notif_quarantined"),
                    rs.getLong("recon_open")))
        .single();
  }

  record OperationalSnapshot(
      long pendingTransactions,
      long pendingUncertainTransactions,
      long failedTransactions,
      long outboxPending,
      long outboxDeadLettered,
      long inboxQuarantined,
      long notificationsFailed,
      long notificationsQuarantined,
      long openReconciliationAnomalies) {

    static final OperationalSnapshot ZERO = new OperationalSnapshot(0, 0, 0, 0, 0, 0, 0, 0, 0);
  }
}
