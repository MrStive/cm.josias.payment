package cm.josias.payment.adapter.observability;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.adapter.observability.PaymentOperationalMetrics.OperationalSnapshot;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderInitCommand;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderRefundCommand;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class PaymentOperationalMetricsTest {

  private static final PaymentProviderGateway FLUTTERWAVE_GATEWAY =
      new PaymentProviderGateway() {
        @Override
        public String supportedProviderCode() {
          return "flutterwave";
        }

        @Override
        public ProviderInitResult initiatePayment(
            ProviderConnectionConfig config, ProviderInitCommand command) {
          throw new UnsupportedOperationException();
        }

        @Override
        public ProviderStatusResult checkTransactionStatus(
            ProviderConnectionConfig config, ProviderStatusQuery query) {
          throw new UnsupportedOperationException();
        }

        @Override
        public ProviderRefundResult initiateRefund(
            ProviderConnectionConfig config, ProviderRefundCommand command) {
          throw new UnsupportedOperationException();
        }

        @Override
        public VerifiedProviderNotification verifyAndParseNotification(
            ProviderConnectionConfig config, RawProviderNotification notification) {
          throw new UnsupportedOperationException();
        }
      };

  @Test
  void registersAllOperationalGaugesAndReflectsSnapshot() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    CircuitBreakerRegistry cbRegistry = CircuitBreakerRegistry.ofDefaults();
    OperationalSnapshot snapshot = new OperationalSnapshot(12, 3, 4, 5, 1, 2, 6, 7, 8);
    Clock clock = Clock.fixed(Instant.parse("2026-12-31T12:00:00Z"), ZoneOffset.UTC);

    new PaymentOperationalMetrics(
        registry, () -> snapshot, List.of(FLUTTERWAVE_GATEWAY), cbRegistry, 5, clock);

    assertThat(registry.get("payment.transactions.pending").gauge().value()).isEqualTo(12.0);
    assertThat(registry.get("payment.transactions.pending.uncertain").gauge().value())
        .isEqualTo(3.0);
    assertThat(registry.get("payment.transactions.failed").gauge().value()).isEqualTo(4.0);
    assertThat(registry.get("payment.outbox.pending").gauge().value()).isEqualTo(5.0);
    assertThat(registry.get("payment.outbox.dead_lettered").gauge().value()).isEqualTo(1.0);
    assertThat(registry.get("payment.inbox.quarantined").gauge().value()).isEqualTo(2.0);
    assertThat(registry.get("payment.notifications.failed").gauge().value()).isEqualTo(6.0);
    assertThat(registry.get("payment.notifications.quarantined").gauge().value()).isEqualTo(7.0);
    assertThat(registry.get("payment.reconciliation.anomalies.open").gauge().value())
        .isEqualTo(8.0);
    assertThat(
            registry
                .get("payment.provider.available")
                .tag("provider", "FLUTTERWAVE")
                .gauge()
                .value())
        .isEqualTo(1.0);
  }

  @Test
  void cachesSnapshotWithinTtlAndRefreshesAfterTtl() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    CircuitBreakerRegistry cbRegistry = CircuitBreakerRegistry.ofDefaults();
    AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-31T12:00:00Z"));
    Clock mutableClock =
        new Clock() {
          @Override
          public ZoneId getZone() {
            return ZoneOffset.UTC;
          }

          @Override
          public Clock withZone(ZoneId zone) {
            return this;
          }

          @Override
          public Instant instant() {
            return now.get();
          }
        };
    AtomicInteger calls = new AtomicInteger();

    new PaymentOperationalMetrics(
        registry,
        () -> {
          int count = calls.incrementAndGet();
          return new OperationalSnapshot(count, 0, 0, 0, 0, 0, 0, 0, 0);
        },
        List.of(FLUTTERWAVE_GATEWAY),
        cbRegistry,
        5,
        mutableClock);

    assertThat(registry.get("payment.transactions.pending").gauge().value()).isEqualTo(1.0);
    assertThat(registry.get("payment.transactions.pending.uncertain").gauge().value())
        .isEqualTo(0.0);
    assertThat(calls.get()).isEqualTo(1);

    now.set(Instant.parse("2026-12-31T12:00:04Z"));
    assertThat(registry.get("payment.transactions.pending").gauge().value()).isEqualTo(1.0);
    assertThat(calls.get()).isEqualTo(1);

    now.set(Instant.parse("2026-12-31T12:00:06Z"));
    assertThat(registry.get("payment.transactions.pending").gauge().value()).isEqualTo(2.0);
    assertThat(calls.get()).isEqualTo(2);
  }

  @Test
  void fallsBackToLastCachedSnapshotOnSupplierFailureAndTracksCircuitBreakerState() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    CircuitBreakerRegistry cbRegistry = CircuitBreakerRegistry.ofDefaults();
    AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-31T12:00:00Z"));
    Clock mutableClock =
        new Clock() {
          @Override
          public ZoneId getZone() {
            return ZoneOffset.UTC;
          }

          @Override
          public Clock withZone(ZoneId zone) {
            return this;
          }

          @Override
          public Instant instant() {
            return now.get();
          }
        };
    AtomicBoolean fail = new AtomicBoolean(false);

    new PaymentOperationalMetrics(
        registry,
        () -> {
          if (fail.get()) {
            throw new IllegalStateException("database temporarily unavailable");
          }
          return new OperationalSnapshot(9, 2, 1, 0, 0, 0, 0, 0, 0);
        },
        List.of(FLUTTERWAVE_GATEWAY),
        cbRegistry,
        5,
        mutableClock);

    assertThat(registry.get("payment.transactions.pending").gauge().value()).isEqualTo(9.0);
    assertThat(
            registry
                .get("payment.provider.available")
                .tag("provider", "FLUTTERWAVE")
                .gauge()
                .value())
        .isEqualTo(1.0);

    fail.set(true);
    now.set(Instant.parse("2026-12-31T12:00:10Z"));
    assertThat(registry.get("payment.transactions.pending").gauge().value()).isEqualTo(9.0);

    cbRegistry.circuitBreaker("FLUTTERWAVE").transitionToOpenState();
    assertThat(
            registry
                .get("payment.provider.available")
                .tag("provider", "FLUTTERWAVE")
                .gauge()
                .value())
        .isEqualTo(0.0);
  }
}
