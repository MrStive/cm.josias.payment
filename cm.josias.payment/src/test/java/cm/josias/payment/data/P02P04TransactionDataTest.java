package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.PaymentTransactionNotFoundException;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P02P04TransactionDataTest extends AbstractPostgresDataTest {

  private static final ApplicationId ALPHA = ApplicationId.of("APP-ALPHA");
  private static final ApplicationId BETA = ApplicationId.of("APP-BETA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Autowired private PaymentRequestRepository requestRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;

  @Test
  void shouldPersistUpdateIsolateAndSummarizeTransactions() {
    Instant now = Instant.parse("2026-12-31T11:00:00Z");
    PaymentRequest request =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            ALPHA,
            Money.positive(new BigDecimal("50000"), XAF),
            "USER-1",
            "EXT-TX-DATA",
            "APP-ALPHA",
            null,
            PaymentMethod.ORANGE_MONEY,
            null,
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    requestRepository.insert(request);

    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            request.getId(),
            ALPHA,
            "PAY-DATA-001",
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            request.getAmount(),
            now,
            now.plusSeconds(900));
    transactionRepository.insert(tx);

    assertThat(transactionRepository.existsInFlightForRequest(request.getId())).isTrue();
    assertThatThrownBy(() -> transactionRepository.loadForApplication(tx.getId(), BETA))
        .isInstanceOf(PaymentTransactionNotFoundException.class);

    PaymentTransaction loaded = transactionRepository.loadForApplication(tx.getId(), ALPHA);
    loaded.markPending("FLW-1", "REF-1", null, false, null, null, now.plusSeconds(5));
    transactionRepository.update(loaded);

    loaded = transactionRepository.loadForApplication(tx.getId(), ALPHA);
    loaded.markSucceeded(
        "FLW-1",
        "REF-1",
        new BigDecimal("500"),
        "EXT-TX-DATA",
        "USER-1",
        null,
        now.plusSeconds(30));
    PaymentTransaction updated = transactionRepository.update(loaded);
    assertThat(updated.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
    assertThat(transactionRepository.existsInFlightForRequest(request.getId())).isFalse();

    Long version =
        jdbcTemplate.queryForObject(
            "SELECT c_version FROM t_payment_transaction WHERE c_id = ?",
            Long.class,
            tx.getId().value());
    assertThat(version).isGreaterThanOrEqualTo(2L);

    var summaries = transactionRepository.findSummariesByPaymentRequestId(ALPHA, request.getId());
    assertThat(summaries).hasSize(1);
    assertThat(summaries.getFirst().status()).isEqualTo("SUCCEEDED");
    assertThat(summaries.getFirst().internalReference()).isEqualTo("PAY-DATA-001");

    var list =
        transactionRepository.findAllForApplication(
            ALPHA, request.getId(), TransactionStatus.SUCCEEDED, null, null, new PageSpec(0, 10));
    assertThat(list).hasSize(1);
  }
}
