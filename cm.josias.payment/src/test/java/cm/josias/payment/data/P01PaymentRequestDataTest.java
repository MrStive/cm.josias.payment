package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.request.DuplicatePaymentRequestException;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestNotFoundException;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P01PaymentRequestDataTest extends AbstractPostgresDataTest {

  private static final ApplicationId ALPHA = ApplicationId.of("APP-ALPHA");
  private static final ApplicationId BETA = ApplicationId.of("APP-BETA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Autowired private PaymentRequestRepository repository;

  @Test
  void shouldPersistIsolateUpdateAndPaginatePaymentRequests() {
    Instant now = Instant.parse("2026-12-31T10:00:00Z");
    PaymentRequest r1 =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            ALPHA,
            Money.positive(new BigDecimal("100000"), XAF),
            "USER-1",
            "EXT-1",
            "SRC-A",
            "desc-1",
            PaymentMethod.ORANGE_MONEY,
            "https://app.example/return",
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    PaymentRequest r2 =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            BETA,
            Money.positive(new BigDecimal("50000"), XAF),
            "USER-2",
            "EXT-1",
            "SRC-B",
            "desc-2",
            PaymentMethod.CARD,
            null,
            FeeBearer.PAYER,
            null,
            now.plusSeconds(3600),
            now.plusSeconds(5));

    repository.insert(r1);
    repository.insert(r2);

    // Cross-application access returns not found
    assertThatThrownBy(() -> repository.loadForApplication(r1.getId(), BETA))
        .isInstanceOf(PaymentRequestNotFoundException.class);

    List<PaymentRequestView> alphaList =
        repository.findAllForApplication(ALPHA, null, null, null, new PageSpec(0, 10));
    assertThat(alphaList).hasSize(1);
    assertThat(alphaList.getFirst().id()).isEqualTo(r1.getId().value());

    // Managed-entity update increments optimistic lock version
    PaymentRequest loaded = repository.loadForApplication(r1.getId(), ALPHA);
    loaded.cancel("no longer needed", now.plusSeconds(60));
    PaymentRequest updated = repository.update(loaded);
    assertThat(updated.getStatus()).isEqualTo(PaymentRequestStatus.CANCELLED);

    Long version =
        jdbcTemplate.queryForObject(
            "SELECT c_version FROM t_payment_request WHERE c_id = ?",
            Long.class,
            r1.getId().value());
    assertThat(version).isGreaterThan(0L);
  }

  @Test
  void shouldEnforcePartialUniqueIndexAndReturnOverdueRequests() {
    Instant now = Instant.parse("2026-12-31T10:00:00Z");
    PaymentRequest active =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            ALPHA,
            Money.positive(new BigDecimal("10000"), XAF),
            "USER-1",
            "EXT-UNIQ",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    repository.insert(active);

    PaymentRequest duplicate =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            ALPHA,
            Money.positive(new BigDecimal("10000"), XAF),
            "USER-1",
            "EXT-UNIQ",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    assertThatThrownBy(() -> repository.insert(duplicate))
        .isInstanceOf(DuplicatePaymentRequestException.class);

    // After cancelling active request, partial unique index allows reusing externalReference
    active.cancel("cancelled", now.plusSeconds(10));
    repository.update(active);
    repository.insert(duplicate);

    // Overdue OPEN query finds requests whose expiresAt <= now
    PaymentRequest overdue =
        PaymentRequest.reconstitute(
            PaymentRequestId.of(UUID.randomUUID()),
            ALPHA,
            Money.positive(new BigDecimal("2000"), XAF),
            "USER-1",
            "EXT-PAST",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            PaymentRequestStatus.OPEN,
            now.minusSeconds(60),
            null,
            null,
            null,
            now.minusSeconds(3600),
            now.minusSeconds(3600));
    repository.insert(overdue);

    List<PaymentRequest> foundOverdue = repository.findOverdueOpenRequests(now, 10);
    assertThat(foundOverdue).extracting(PaymentRequest::getId).containsExactly(overdue.getId());
  }
}
