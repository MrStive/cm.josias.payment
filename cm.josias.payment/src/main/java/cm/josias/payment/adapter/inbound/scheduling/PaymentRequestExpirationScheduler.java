package cm.josias.payment.adapter.inbound.scheduling;

import cm.josias.payment.application.usecase.ExpireOverduePaymentRequestsUseCase;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(
    prefix = "payment.requests",
    name = "expiration-sweep-enabled",
    havingValue = "true",
    matchIfMissing = true)
public class PaymentRequestExpirationScheduler {

  private final ExpireOverduePaymentRequestsUseCase expireUseCase;

  public PaymentRequestExpirationScheduler(ExpireOverduePaymentRequestsUseCase expireUseCase) {
    this.expireUseCase = expireUseCase;
  }

  @Scheduled(fixedDelayString = "${payment.requests.expiration-sweep-delay-ms:60000}")
  public void sweepOverduePaymentRequests() {
    int expired = expireUseCase.execute();
    if (expired > 0) {
      log.info("Expired {} overdue payment request(s)", expired);
    }
  }
}
