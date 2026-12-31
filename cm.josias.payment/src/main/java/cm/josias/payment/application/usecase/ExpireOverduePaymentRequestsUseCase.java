package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@TransactionalUseCase
public class ExpireOverduePaymentRequestsUseCase {

  private final PaymentRequestRepository paymentRequestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final int batchSize;
  private final Clock clock;

  public ExpireOverduePaymentRequestsUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      int batchSize,
      Clock clock) {
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.batchSize = Math.max(1, batchSize);
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public int execute() {
    Instant now = clock.instant();
    List<PaymentRequest> overdue = paymentRequestRepository.findOverdueOpenRequests(now, batchSize);
    int expiredCount = 0;
    for (PaymentRequest request : overdue) {
      PaymentExpiredEvent event = request.expire(now);
      paymentRequestRepository.update(request);
      statusHistoryRepository.append(
          new PaymentStatusChange(
              UUID.randomUUID(),
              request.getApplicationId(),
              PaymentEntityType.PAYMENT_REQUEST,
              request.getId().value().toString(),
              PaymentRequestStatus.OPEN.name(),
              PaymentRequestStatus.EXPIRED.name(),
              "EXPIRATION_SWEEP",
              null,
              event.reason(),
              "system",
              now));
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              request.getApplicationId(),
              PaymentEntityType.PAYMENT_REQUEST,
              request.getId().value().toString(),
              "PAYMENT_REQUEST_EXPIRED",
              "system",
              ActorType.SYSTEM,
              PaymentRequestStatus.OPEN.name(),
              PaymentRequestStatus.EXPIRED.name(),
              event.reason(),
              null,
              null,
              null,
              now));
      domainEventPublisher.publishPaymentExpired(event);
      expiredCount++;
    }
    return expiredCount;
  }
}
