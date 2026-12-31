package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListTransactionStatusHistoryUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;

  public ListTransactionStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
  }

  public List<StatusHistoryView> execute(UUID transactionId, int page, int size) {
    Objects.requireNonNull(transactionId, "transactionId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentTransactionId txId = PaymentTransactionId.of(transactionId);
    transactionRepository.loadForApplication(txId, applicationId);
    return statusHistoryRepository.findByEntity(
        applicationId,
        PaymentEntityType.PAYMENT_TRANSACTION,
        txId.value().toString(),
        new PageSpec(page, size));
  }
}
