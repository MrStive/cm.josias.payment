package cm.josias.payment.adapter.persistence.jpa.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class JpaMapperTest {

  private final JpaMapper mapper = Mappers.getMapper(JpaMapper.class);

  @Test
  void shouldMapPaymentRequestDomainToJpaAndBack() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T10:00:00Z");
    Instant expires = Instant.parse("2027-01-01T10:00:00Z");
    PaymentRequest domain =
        PaymentRequest.create(
            PaymentRequestId.of(id),
            ApplicationId.of("APP-ALPHA"),
            Money.positive(new BigDecimal("100000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-1",
            "SRC-A",
            "desc",
            PaymentMethod.CARD,
            "https://app.example/return",
            FeeBearer.PAYER,
            "RS_1",
            expires,
            now);

    PaymentRequestJpa jpa = mapper.fromDomain(domain);
    PaymentRequest reconstituted = mapper.toDomain(jpa);

    assertThat(jpa.getId()).isEqualTo(id);
    assertThat(jpa.getApplicationId()).isEqualTo("APP-ALPHA");
    assertThat(jpa.getStatus()).isEqualTo("OPEN");
    assertThat(reconstituted.getId()).isEqualTo(domain.getId());
    assertThat(reconstituted.getPayerReference()).isEqualTo(domain.getPayerReference());
    assertThat(reconstituted.getFeeBearer()).isEqualTo(FeeBearer.PAYER);
    assertThat(reconstituted.getPreferredMethod()).isEqualTo(PaymentMethod.CARD);
  }

  @Test
  void shouldUpdateManagedEntityWithoutOverwritingIdentityVersionOrDeletedFlag() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T10:00:00Z");
    PaymentRequest domain =
        PaymentRequest.create(
            PaymentRequestId.of(id),
            ApplicationId.of("APP-ALPHA"),
            Money.positive(new BigDecimal("5000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-1",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    PaymentRequestJpa managed = mapper.fromDomain(domain);
    managed.markAsNotDeleted();
    long initialVersion = managed.getVersion();

    domain.cancel("client cancelled", now.plusSeconds(60));
    mapper.updateFromDomain(domain, managed);

    assertThat(managed.getId()).isEqualTo(id);
    assertThat(managed.getStatus()).isEqualTo(PaymentRequestStatus.CANCELLED.name());
    assertThat(managed.getCancellationReason()).isEqualTo("client cancelled");
    assertThat(managed.getCancelledAt()).isEqualTo(now.plusSeconds(60));
    assertThat(managed.getVersion()).isEqualTo(initialVersion);
    assertThat(managed.isDeleted()).isFalse();
  }
}
