package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.util.Objects;
import java.util.UUID;

public class GetTransactionByIdUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;

  public GetTransactionByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
  }

  public PaymentTransactionView execute(UUID transactionId) {
    Objects.requireNonNull(transactionId, "transactionId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    return PaymentTransactionMapping.toView(
        transactionRepository.loadForApplication(
            PaymentTransactionId.of(transactionId), applicationId));
  }
}
