package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.request.DuplicatePaymentRequestException;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestNotFoundException;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

class JpaPaymentRequestRepository implements PaymentRequestRepository {

  private static final List<String> ACTIVE_OR_COMPLETED_STATUSES =
      List.of(
          PaymentRequestStatus.OPEN.name(),
          PaymentRequestStatus.PROCESSING.name(),
          PaymentRequestStatus.COMPLETED.name());

  private final PaymentRequestSpringRepository springRepository;
  private final JpaMapper jpaMapper;

  JpaPaymentRequestRepository(
      PaymentRequestSpringRepository springRepository, JpaMapper jpaMapper) {
    this.springRepository = springRepository;
    this.jpaMapper = jpaMapper;
  }

  @Override
  public void insert(PaymentRequest request) {
    PaymentRequestJpa jpa = jpaMapper.fromDomain(request);
    try {
      springRepository.saveAndFlush(jpa);
    } catch (RuntimeException ex) {
      if (isUniqueConstraintViolation(ex)) {
        throw new DuplicatePaymentRequestException();
      }
      throw ex;
    }
  }

  private static boolean isUniqueConstraintViolation(Throwable throwable) {
    Throwable current = throwable;
    while (current != null) {
      if (current instanceof DataIntegrityViolationException) {
        return true;
      }
      if (current instanceof SQLException sqlEx && "23505".equals(sqlEx.getSQLState())) {
        return true;
      }
      String message = current.getMessage();
      if (message != null && message.contains("uk_payment_request_app_ext_ref_active")) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  @Override
  public PaymentRequest update(PaymentRequest request) {
    PaymentRequestJpa managed =
        springRepository
            .findByIdAndApplicationId(request.getId().value(), request.getApplicationId().value())
            .orElseThrow(PaymentRequestNotFoundException::new);
    jpaMapper.updateFromDomain(request, managed);
    return jpaMapper.toDomain(springRepository.saveAndFlush(managed));
  }

  @Override
  public PaymentRequest loadForApplication(PaymentRequestId id, ApplicationId applicationId) {
    return findForApplication(id, applicationId).orElseThrow(PaymentRequestNotFoundException::new);
  }

  @Override
  public Optional<PaymentRequest> findForApplication(
      PaymentRequestId id, ApplicationId applicationId) {
    return springRepository
        .findByIdAndApplicationId(id.value(), applicationId.value())
        .map(jpaMapper::toDomain);
  }

  @Override
  public List<PaymentRequest> findActiveByApplicationAndExternalReference(
      ApplicationId applicationId, String externalReference) {
    return springRepository
        .findActiveByApplicationAndExternalReference(
            applicationId.value(), externalReference, ACTIVE_OR_COMPLETED_STATUSES)
        .stream()
        .map(jpaMapper::toDomain)
        .toList();
  }

  @Override
  public List<PaymentRequestView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable PaymentRequestStatus status,
      @Nullable String externalReference,
      @Nullable String payerReference,
      PageSpec page) {
    return springRepository
        .findFilteredForApplication(
            applicationId.value(),
            status == null ? null : status.name(),
            externalReference,
            payerReference,
            PageRequest.of(page.page(), page.size()))
        .stream()
        .map(jpaMapper::toView)
        .toList();
  }

  @Override
  public List<PaymentRequest> findOverdueOpenRequests(Instant now, int limit) {
    return springRepository
        .findOverdueOpenRequests(now, PageRequest.of(0, Math.max(1, limit)))
        .stream()
        .map(jpaMapper::toDomain)
        .toList();
  }

  void softDelete(PaymentRequestId id) {
    springRepository.deleteById(id.value());
  }
}
