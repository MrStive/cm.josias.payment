package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentAttemptSummaryView;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.PaymentTransactionNotFoundException;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;

class JpaPaymentTransactionRepository implements PaymentTransactionRepository {

  private static final List<String> IN_FLIGHT_STATUSES =
      List.of(TransactionStatus.INITIATED.name(), TransactionStatus.PENDING.name());

  private final PaymentTransactionSpringRepository springRepository;
  private final JpaMapper jpaMapper;

  JpaPaymentTransactionRepository(
      PaymentTransactionSpringRepository springRepository, JpaMapper jpaMapper) {
    this.springRepository = springRepository;
    this.jpaMapper = jpaMapper;
  }

  @Override
  public void insert(PaymentTransaction transaction) {
    springRepository.saveAndFlush(jpaMapper.fromDomain(transaction));
  }

  @Override
  public PaymentTransaction update(PaymentTransaction transaction) {
    PaymentTransactionJpa managed =
        springRepository
            .findByIdAndApplicationId(
                transaction.getId().value(), transaction.getApplicationId().value())
            .orElseThrow(PaymentTransactionNotFoundException::new);
    jpaMapper.updateFromDomain(transaction, managed);
    return jpaMapper.toDomain(springRepository.saveAndFlush(managed));
  }

  @Override
  public PaymentTransaction loadForApplication(
      PaymentTransactionId id, ApplicationId applicationId) {
    return findForApplication(id, applicationId)
        .orElseThrow(PaymentTransactionNotFoundException::new);
  }

  @Override
  public Optional<PaymentTransaction> findForApplication(
      PaymentTransactionId id, ApplicationId applicationId) {
    return springRepository
        .findByIdAndApplicationId(id.value(), applicationId.value())
        .map(jpaMapper::toDomain);
  }

  @Override
  public Optional<PaymentTransaction> findByProviderOrInternalReference(
      ProviderCode providerCode,
      @Nullable String providerTransactionId,
      @Nullable String internalReference) {
    if (providerTransactionId != null && !providerTransactionId.isBlank()) {
      Optional<PaymentTransaction> byProviderId =
          springRepository
              .findByProviderCodeAndProviderTransactionId(
                  providerCode.value(), providerTransactionId.trim())
              .map(jpaMapper::toDomain);
      if (byProviderId.isPresent()) {
        return byProviderId;
      }
    }
    if (internalReference != null && !internalReference.isBlank()) {
      return springRepository
          .findByProviderCodeAndInternalReference(providerCode.value(), internalReference.trim())
          .map(jpaMapper::toDomain);
    }
    return Optional.empty();
  }

  @Override
  public boolean existsInFlightForRequest(PaymentRequestId paymentRequestId) {
    return springRepository.countByPaymentRequestIdAndStatusIn(
            paymentRequestId.value(), IN_FLIGHT_STATUSES)
        > 0;
  }

  @Override
  public List<PaymentAttemptSummaryView> findSummariesByPaymentRequestId(
      ApplicationId applicationId, PaymentRequestId paymentRequestId) {
    return springRepository
        .findByApplicationAndPaymentRequest(applicationId.value(), paymentRequestId.value())
        .stream()
        .map(jpaMapper::toAttemptSummaryView)
        .toList();
  }

  @Override
  public List<PaymentTransactionView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable PaymentRequestId paymentRequestId,
      @Nullable TransactionStatus status,
      @Nullable PaymentMethod paymentMethod,
      @Nullable ProviderCode providerCode,
      PageSpec page) {
    return springRepository
        .findFilteredForApplication(
            applicationId.value(),
            paymentRequestId == null ? null : paymentRequestId.value(),
            status == null ? null : status.name(),
            paymentMethod == null ? null : paymentMethod.name(),
            providerCode == null ? null : providerCode.value(),
            PageRequest.of(page.page(), page.size()))
        .stream()
        .map(jpaMapper::toView)
        .toList();
  }

  @Override
  public List<PaymentTransaction> findByProviderAndInitiatedBetween(
      ProviderCode providerCode, Instant fromInclusive, Instant toExclusive) {
    return springRepository
        .findByProviderAndInitiatedBetween(providerCode.value(), fromInclusive, toExclusive)
        .stream()
        .map(jpaMapper::toDomain)
        .toList();
  }

  @Override
  public List<PaymentTransaction> findPendingTransactions(int limit) {
    return springRepository.findPendingTransactions(PageRequest.of(0, limit)).stream()
        .map(jpaMapper::toDomain)
        .toList();
  }

  void softDelete(PaymentTransactionId id) {
    springRepository.deleteById(id.value());
  }
}
