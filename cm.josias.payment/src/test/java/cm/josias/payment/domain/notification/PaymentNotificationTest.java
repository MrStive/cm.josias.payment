package cm.josias.payment.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentNotificationTest {

  private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");

  @Test
  void shouldRejectReplayOfUnauthenticatedNotification() {
    PaymentNotification n =
        PaymentNotification.receiveRaw(
            PaymentNotificationId.of(UUID.randomUUID()),
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            "a".repeat(64),
            "{}",
            NOW);
    n.markRejectedUnauthenticated("invalid verif-hash", NOW.plusSeconds(1));

    assertThat(n.isAuthenticated()).isFalse();
    assertThat(n.getStatus()).isEqualTo(NotificationStatus.REJECTED_UNAUTHENTICATED);
    assertThat(n.getAttempts()).isEqualTo(1);
    assertThatThrownBy(() -> n.prepareReplay(NOW.plusSeconds(2)))
        .isInstanceOf(InvalidNotificationStateException.class);
  }

  @Test
  void shouldAllowReplayOfAuthenticatedQuarantinedOrFailedNotificationOnly() {
    PaymentNotification n =
        PaymentNotification.receiveRaw(
            PaymentNotificationId.of(UUID.randomUUID()),
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            "b".repeat(64),
            "{\"event\":\"charge.completed\"}",
            NOW);
    n.recordParsedMetadata(
        "evt-1",
        "charge.completed",
        "tx-1",
        "flw-ref-1",
        "PAY-1",
        "SUCCEEDED",
        Money.nonNegative(new BigDecimal("10000"), CurrencyCode.of("XAF")),
        NOW.plusSeconds(1));
    n.linkTransaction(
        PaymentTransactionId.of(UUID.randomUUID()), ApplicationId.of("APP-ALPHA"), NOW);
    n.markQuarantined("unknown ref", NOW.plusSeconds(2));

    assertThat(n.isAuthenticated()).isTrue();
    n.prepareReplay(NOW.plusSeconds(3));
    assertThat(n.getFailureReason()).isNull();

    n.markProcessed(NOW.plusSeconds(4));
    assertThat(n.getStatus()).isEqualTo(NotificationStatus.PROCESSED);
    assertThat(n.getAttempts()).isEqualTo(2);
    assertThatThrownBy(() -> n.prepareReplay(NOW.plusSeconds(5)))
        .isInstanceOf(InvalidNotificationStateException.class);
  }
}
