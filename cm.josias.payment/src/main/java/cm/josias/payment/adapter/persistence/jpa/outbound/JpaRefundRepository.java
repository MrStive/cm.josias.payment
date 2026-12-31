package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundNotFoundException;
import cm.josias.payment.domain.refund.RefundStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;

class JpaRefundRepository implements RefundRepository {

  private static final List<String> RESERVED_OR_CONFIRMED_STATUSES =
      List.of(
          RefundStatus.INITIATED.name(),
          RefundStatus.PENDING.name(),
          RefundStatus.SUCCEEDED.name());

  private final RefundSpringRepository springRepository;
  private final JpaMapper jpaMapper;

  JpaRefundRepository(RefundSpringRepository springRepository, JpaMapper jpaMapper) {
    this.springRepository = springRepository;
    this.jpaMapper = jpaMapper;
  }

  @Override
  public void insert(Refund refund) {
    springRepository.saveAndFlush(jpaMapper.fromDomain(refund));
  }

  @Override
  public Refund update(Refund refund) {
    RefundJpa managed =
        springRepository
            .findByIdAndApplicationId(refund.getId().value(), refund.getApplicationId().value())
            .orElseThrow(RefundNotFoundException::new);
    jpaMapper.updateFromDomain(refund, managed);
    return jpaMapper.toDomain(springRepository.saveAndFlush(managed));
  }

  @Override
  public Refund loadForApplication(RefundId id, ApplicationId applicationId) {
    return findForApplication(id, applicationId).orElseThrow(RefundNotFoundException::new);
  }

  @Override
  public Optional<Refund> findForApplication(RefundId id, ApplicationId applicationId) {
    return springRepository
        .findByIdAndApplicationId(id.value(), applicationId.value())
        .map(jpaMapper::toDomain);
  }

  @Override
  public List<RefundView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable UUID originalPaymentId,
      @Nullable RefundStatus status,
      @Nullable RefundExecutionMode executionMode,
      PageSpec page) {
    return springRepository
        .findFilteredForApplication(
            applicationId.value(),
            originalPaymentId,
            status == null ? null : status.name(),
            executionMode == null ? null : executionMode.name(),
            PageRequest.of(page.page(), page.size()))
        .stream()
        .map(jpaMapper::toView)
        .toList();
  }

  @Override
  public BigDecimal sumReservedOrConfirmedAmount(
      ApplicationId applicationId, PaymentEntityType originalPaymentType, UUID originalPaymentId) {
    List<BigDecimal> amounts =
        springRepository.findAmountsByOriginalPaymentAndStatusIn(
            applicationId.value(),
            originalPaymentType.name(),
            originalPaymentId,
            RESERVED_OR_CONFIRMED_STATUSES);
    return amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  @Override
  public boolean existsConfirmedForOriginalPayment(
      ApplicationId applicationId, PaymentEntityType originalPaymentType, UUID originalPaymentId) {
    return springRepository.countConfirmedByOriginalPayment(
            applicationId.value(), originalPaymentType.name(), originalPaymentId)
        > 0;
  }

  void softDelete(RefundId id) {
    springRepository.deleteById(id.value());
  }
}
