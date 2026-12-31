package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public class ListTransactionsUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;

  public ListTransactionsUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
  }

  public List<PaymentTransactionView> execute(
      @Nullable UUID paymentRequestId,
      @Nullable String status,
      @Nullable String paymentMethod,
      @Nullable String providerCode,
      int page,
      int size) {
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentRequestId reqId =
        paymentRequestId == null ? null : PaymentRequestId.of(paymentRequestId);
    TransactionStatus parsedStatus = PaymentTransactionMapping.parseOptionalStatus(status);
    PaymentMethod parsedMethod = PaymentTransactionMapping.parseOptionalMethod(paymentMethod);
    ProviderCode parsedProvider =
        (providerCode == null || providerCode.isBlank()) ? null : ProviderCode.of(providerCode);
    return transactionRepository.findAllForApplication(
        applicationId, reqId, parsedStatus, parsedMethod, parsedProvider, new PageSpec(page, size));
  }
}
