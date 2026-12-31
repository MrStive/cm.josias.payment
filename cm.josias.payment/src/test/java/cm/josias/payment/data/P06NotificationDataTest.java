package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.outbound.PaymentNotificationRepository.DuplicateProviderEventException;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.notification.NotificationStatus;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P06NotificationDataTest extends AbstractPostgresDataTest {

  private static final ProviderCode FLW = ProviderCode.of("FLUTTERWAVE");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Autowired private PaymentNotificationRepository notificationRepository;
  @Autowired private PaymentRequestRepository requestRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;

  @Test
  void shouldEnforcePartialUniqueIndexOnlyForAuthenticatedActiveOrProcessedEvents() {
    Instant now = Instant.parse("2026-12-31T12:00:00Z");

    // 1. Unauthenticated rows never block a later valid event
    PaymentNotification unauth1 = rawNotification(now);
    notificationRepository.insert(unauth1);
    unauth1.markRejectedUnauthenticated("bad hash", now.plusSeconds(1));
    notificationRepository.update(unauth1);

    // 2. First authenticated processed event succeeds
    PaymentNotification valid = rawNotification(now.plusSeconds(2));
    notificationRepository.insert(valid);
    valid.recordParsedMetadata(
        "evt-unique-1",
        "charge.completed",
        "FLW-999",
        "REF-999",
        "PAY-999",
        "SUCCEEDED",
        Money.nonNegative(new BigDecimal("10000"), XAF),
        now.plusSeconds(3));
    valid.markProcessed(now.plusSeconds(4));
    notificationRepository.update(valid);

    assertThat(
            notificationRepository.existsActiveOrProcessedEvent(
                FLW, "evt-unique-1", PaymentNotificationId.of(UUID.randomUUID())))
        .isTrue();

    // 3. Second authenticated event with same providerEventId triggers unique violation
    PaymentNotification dup = rawNotification(now.plusSeconds(5));
    notificationRepository.insert(dup);
    dup.recordParsedMetadata(
        "evt-unique-1",
        "charge.completed",
        "FLW-999",
        "REF-999",
        "PAY-999",
        "SUCCEEDED",
        Money.nonNegative(new BigDecimal("10000"), XAF),
        now.plusSeconds(6));
    assertThatThrownBy(() -> notificationRepository.update(dup))
        .isInstanceOf(DuplicateProviderEventException.class);

    // 4. Marking it DUPLICATE succeeds and is queryable
    dup.markDuplicate("duplicate eventId", now.plusSeconds(7));
    notificationRepository.update(dup);

    assertThat(
            notificationRepository.findAll(FLW, NotificationStatus.DUPLICATE, new PageSpec(0, 10)))
        .hasSize(1);
    assertThat(
            notificationRepository.findAll(FLW, NotificationStatus.PROCESSED, new PageSpec(0, 10)))
        .hasSize(1);
  }

  @Test
  void shouldLookupTransactionByProviderOrInternalReference() {
    Instant now = Instant.parse("2026-12-31T12:00:00Z");
    ApplicationId alpha = ApplicationId.of("APP-ALPHA");
    PaymentRequest req =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            alpha,
            Money.positive(new BigDecimal("15000"), XAF),
            "PAYER-1",
            "EXT-NOTIF-1",
            "APP-ALPHA",
            null,
            PaymentMethod.ORANGE_MONEY,
            null,
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    requestRepository.insert(req);

    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            req.getId(),
            alpha,
            "PAY-LOOKUP-1",
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            req.getAmount(),
            now,
            now.plusSeconds(900));
    tx.markPending("FLW-LOOKUP-77", "REF-77", null, false, null, null, now);
    transactionRepository.insert(tx);

    assertThat(transactionRepository.findByProviderOrInternalReference(FLW, "FLW-LOOKUP-77", null))
        .isPresent()
        .get()
        .extracting(PaymentTransaction::getId)
        .isEqualTo(tx.getId());
    assertThat(transactionRepository.findByProviderOrInternalReference(FLW, null, "PAY-LOOKUP-1"))
        .isPresent()
        .get()
        .extracting(PaymentTransaction::getId)
        .isEqualTo(tx.getId());
    assertThat(transactionRepository.findByProviderOrInternalReference(FLW, "NOPE", "NOPE"))
        .isEmpty();
  }

  private static PaymentNotification rawNotification(Instant at) {
    return PaymentNotification.receiveRaw(
        PaymentNotificationId.of(UUID.randomUUID()),
        FLW,
        ProviderEnvironment.SANDBOX,
        "a".repeat(64),
        "{\"event\":\"charge.completed\"}",
        at);
  }
}
