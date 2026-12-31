package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.TransactionReceiptView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.util.Objects;
import java.util.UUID;

public class GetTransactionReceiptUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentRequestRepository requestRepository;

  public GetTransactionReceiptUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.requestRepository = Objects.requireNonNull(requestRepository, "requestRepository");
  }

  public TransactionReceiptView execute(UUID transactionId) {
    Objects.requireNonNull(transactionId, "transactionId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentTransaction tx =
        transactionRepository.loadForApplication(
            PaymentTransactionId.of(transactionId), applicationId);
    PaymentRequest request =
        requestRepository.loadForApplication(tx.getPaymentRequestId(), applicationId);
    return new TransactionReceiptView(
        tx.getId().value(),
        request.getId().value(),
        applicationId.value(),
        tx.getInternalReference(),
        request.getExternalReference().value(),
        request.getPayerReference().value(),
        tx.getPaymentMethod().name(),
        tx.getProviderCode().value(),
        tx.getProviderReference(),
        tx.getAmount().amount(),
        tx.getAmount().currency().value(),
        tx.getProviderFeeAmount(),
        tx.getStatus().name(),
        tx.getInitiatedAt(),
        tx.getConfirmedAt());
  }
}
