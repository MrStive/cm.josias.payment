package cm.josias.payment.domain.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.request.PaymentRequestId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentTransactionTest {

  private static final Instant NOW = Instant.parse("2026-12-31T11:00:00Z");
  private static final Instant EXPIRES = NOW.plusSeconds(900);
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Test
  void shouldRejectNonElectronicMethodsAndInvalidExpiry() {
    assertThatThrownBy(
            () ->
                PaymentTransaction.initiate(
                    PaymentTransactionId.of(UUID.randomUUID()),
                    PaymentRequestId.of(UUID.randomUUID()),
                    APP,
                    "PAY-1",
                    ProviderCode.of("FLUTTERWAVE"),
                    ProviderEnvironment.SANDBOX,
                    PaymentMethod.CASH,
                    Money.positive(new BigDecimal("1000"), XAF),
                    NOW,
                    EXPIRES))
        .isInstanceOf(InvalidDomainValueException.class)
        .hasMessageContaining("not an electronic");

    assertThatThrownBy(
            () ->
                PaymentTransaction.initiate(
                    PaymentTransactionId.of(UUID.randomUUID()),
                    PaymentRequestId.of(UUID.randomUUID()),
                    APP,
                    "PAY-2",
                    ProviderCode.of("FLUTTERWAVE"),
                    ProviderEnvironment.SANDBOX,
                    PaymentMethod.ORANGE_MONEY,
                    Money.positive(new BigDecimal("1000"), XAF),
                    NOW,
                    NOW))
        .isInstanceOf(InvalidDomainValueException.class)
        .hasMessageContaining("strictly after");
  }

  @Test
  void shouldEnforceFullStateMachineAndNeverAllowSucceededToFailed() {
    PaymentTransaction tx = newInitiated(PaymentMethod.ORANGE_MONEY);
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.INITIATED);

    // INITIATED cannot be cancelled or expired directly
    assertThatThrownBy(() -> tx.cancel("bad", "EXT-1", "USER-1", null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);
    assertThatThrownBy(() -> tx.expire("bad", "EXT-1", "USER-1", null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);

    // INITIATED -> PENDING
    tx.markPending("FLW-1", "REF-1", null, false, null, null, NOW.plusSeconds(5));
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.PENDING);
    assertThat(tx.isUncertain()).isFalse();

    // PENDING -> SUCCEEDED
    PaymentSucceededEvent succeeded =
        tx.markSucceeded(
            "FLW-1",
            "REF-1",
            new BigDecimal("750"),
            "EXT-1",
            "USER-1",
            "APP-ALPHA",
            NOW.plusSeconds(30));
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
    assertThat(tx.getProviderFeeAmount()).isEqualByComparingTo("750");
    assertThat(succeeded.confirmedAt()).isEqualTo(NOW.plusSeconds(30));

    // SUCCEEDED must NEVER transition to FAILED, CANCELLED, EXPIRED, or PENDING
    assertThatThrownBy(
            () ->
                tx.markFailed(
                    "FLW-1", "REF-1", "LATE", "late webhook", "EXT-1", "USER-1", null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);
    assertThatThrownBy(() -> tx.cancel("late cancel", "EXT-1", "USER-1", null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);
    assertThatThrownBy(() -> tx.expire("late expire", "EXT-1", "USER-1", null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);
    assertThatThrownBy(() -> tx.markPending("FLW-1", "REF-1", null, false, null, null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);
  }

  @Test
  void shouldSupportFailedCancelledAndExpiredTransitionsFromPending() {
    PaymentTransaction toFail = newInitiated(PaymentMethod.MTN_MOMO);
    toFail.markPending("TX-1", "REF-1", null, true, "TIMEOUT", "timed out", NOW.plusSeconds(2));
    assertThat(toFail.isUncertain()).isTrue();
    PaymentFailedEvent failed =
        toFail.markFailed(
            "TX-1", "REF-1", "DECLINED", "insufficient funds", "EXT-2", "USER-2", null, NOW);
    assertThat(toFail.getStatus()).isEqualTo(TransactionStatus.FAILED);
    assertThat(toFail.isUncertain()).isFalse();
    assertThat(failed.failureCode()).isEqualTo("DECLINED");
    assertThatThrownBy(
            () -> toFail.markSucceeded("TX-1", "REF-1", null, "EXT-2", "USER-2", null, NOW))
        .isInstanceOf(InvalidTransactionStateException.class);

    PaymentTransaction toCancel = newInitiated(PaymentMethod.CARD);
    toCancel.markPending(null, null, "https://hosted/pay", false, null, null, NOW);
    var cancelled = toCancel.cancel("user abandoned", "EXT-3", "USER-3", null, NOW.plusSeconds(10));
    assertThat(toCancel.getStatus()).isEqualTo(TransactionStatus.CANCELLED);
    assertThat(cancelled.transactionId()).isEqualTo(toCancel.getId().value());

    PaymentTransaction toExpire = newInitiated(PaymentMethod.CARD);
    toExpire.markPending(null, null, "https://hosted/pay", false, null, null, NOW);
    var expired = toExpire.expire("window elapsed", "EXT-4", "USER-4", null, EXPIRES);
    assertThat(toExpire.getStatus()).isEqualTo(TransactionStatus.EXPIRED);
    assertThat(expired.transactionId()).isEqualTo(toExpire.getId().value());
  }

  private static PaymentTransaction newInitiated(PaymentMethod method) {
    return PaymentTransaction.initiate(
        PaymentTransactionId.of(UUID.randomUUID()),
        PaymentRequestId.of(UUID.randomUUID()),
        APP,
        "PAY-" + UUID.randomUUID().toString().substring(0, 8),
        ProviderCode.of("FLUTTERWAVE"),
        ProviderEnvironment.SANDBOX,
        method,
        Money.positive(new BigDecimal("50000"), XAF),
        NOW,
        EXPIRES);
  }
}
