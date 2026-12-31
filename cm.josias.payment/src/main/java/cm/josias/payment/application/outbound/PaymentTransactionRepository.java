package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentAttemptSummaryView;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface PaymentTransactionRepository {

  void insert(PaymentTransaction transaction);

  PaymentTransaction update(PaymentTransaction transaction);

  PaymentTransaction loadForApplication(PaymentTransactionId id, ApplicationId applicationId);

  Optional<PaymentTransaction> findForApplication(
      PaymentTransactionId id, ApplicationId applicationId);

  Optional<PaymentTransaction> findByProviderOrInternalReference(
      ProviderCode providerCode,
      @Nullable String providerTransactionId,
      @Nullable String internalReference);

  boolean existsInFlightForRequest(PaymentRequestId paymentRequestId);

  List<PaymentAttemptSummaryView> findSummariesByPaymentRequestId(
      ApplicationId applicationId, PaymentRequestId paymentRequestId);

  List<PaymentTransactionView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable PaymentRequestId paymentRequestId,
      @Nullable TransactionStatus status,
      @Nullable PaymentMethod paymentMethod,
      @Nullable ProviderCode providerCode,
      PageSpec page);

  List<PaymentTransaction> findByProviderAndInitiatedBetween(
      ProviderCode providerCode, Instant fromInclusive, Instant toExclusive);

  List<PaymentTransaction> findPendingTransactions(int limit);
}
