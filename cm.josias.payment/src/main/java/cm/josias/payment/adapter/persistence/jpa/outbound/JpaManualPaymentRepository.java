package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentNotFoundException;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;

class JpaManualPaymentRepository implements ManualPaymentRepository {

  private final ManualPaymentSpringRepository springRepository;
  private final JpaMapper jpaMapper;

  JpaManualPaymentRepository(ManualPaymentSpringRepository springRepository, JpaMapper jpaMapper) {
    this.springRepository = springRepository;
    this.jpaMapper = jpaMapper;
  }

  @Override
  public void insert(ManualPayment manualPayment) {
    springRepository.saveAndFlush(jpaMapper.fromDomain(manualPayment));
  }

  @Override
  public ManualPayment update(ManualPayment manualPayment) {
    ManualPaymentJpa managed =
        springRepository
            .findByIdAndApplicationId(
                manualPayment.getId().value(), manualPayment.getApplicationId().value())
            .orElseThrow(ManualPaymentNotFoundException::new);
    jpaMapper.updateFromDomain(manualPayment, managed);
    return jpaMapper.toDomain(springRepository.saveAndFlush(managed));
  }

  @Override
  public ManualPayment loadForApplication(ManualPaymentId id, ApplicationId applicationId) {
    return findForApplication(id, applicationId).orElseThrow(ManualPaymentNotFoundException::new);
  }

  @Override
  public Optional<ManualPayment> findForApplication(
      ManualPaymentId id, ApplicationId applicationId) {
    return springRepository
        .findByIdAndApplicationId(id.value(), applicationId.value())
        .map(jpaMapper::toDomain);
  }

  @Override
  public List<ManualPaymentView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable ManualPaymentStatus status,
      @Nullable PaymentMethod paymentMethod,
      @Nullable String externalReference,
      @Nullable String payerReference,
      PageSpec page) {
    return springRepository
        .findFilteredForApplication(
            applicationId.value(),
            status == null ? null : status.name(),
            paymentMethod == null ? null : paymentMethod.name(),
            externalReference,
            payerReference,
            PageRequest.of(page.page(), page.size()))
        .stream()
        .map(jpaMapper::toView)
        .toList();
  }

  @Override
  public List<ManualPayment> findPotentialDuplicates(
      ApplicationId applicationId,
      PaymentMethod paymentMethod,
      Money amount,
      String payerReference,
      String externalReference) {
    return springRepository
        .findPotentialDuplicates(
            applicationId.value(),
            paymentMethod.name(),
            amount.currency().value(),
            amount.amount(),
            payerReference,
            externalReference,
            PageRequest.of(0, 5))
        .stream()
        .map(jpaMapper::toDomain)
        .toList();
  }

  void softDelete(ManualPaymentId id) {
    springRepository.deleteById(id.value());
  }
}
