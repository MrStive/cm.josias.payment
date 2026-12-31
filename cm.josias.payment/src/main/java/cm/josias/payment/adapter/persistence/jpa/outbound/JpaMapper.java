package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.util.List;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface JpaMapper {

  default PaymentRequestJpa fromDomain(PaymentRequest source) {
    PaymentRequestJpa jpa = new PaymentRequestJpa();
    jpa.setId(source.getId().value());
    jpa.setApplicationId(source.getApplicationId().value());
    jpa.setAmount(source.getAmount().amount());
    jpa.setCurrency(source.getAmount().currency().value());
    jpa.setPayerReference(source.getPayerReference().value());
    jpa.setExternalReference(source.getExternalReference().value());
    jpa.setSourceSystem(source.getSourceSystem() == null ? null : source.getSourceSystem().value());
    jpa.setDescription(source.getDescription() == null ? null : source.getDescription().value());
    jpa.setPreferredMethod(
        source.getPreferredMethod() == null ? null : source.getPreferredMethod().name());
    jpa.setReturnUrl(source.getReturnUrl());
    jpa.setFeeBearer(source.getFeeBearer().name());
    jpa.setSubaccountId(source.getSubaccountId() == null ? null : source.getSubaccountId().value());
    jpa.setExpiresAt(source.getExpiresAt());
    jpa.setCreatedAt(source.getCreatedAt());
    updateFromDomain(source, jpa);
    return jpa;
  }

  default void updateFromDomain(PaymentRequest source, PaymentRequestJpa target) {
    target.setStatus(source.getStatus().name());
    target.setCancelledAt(source.getCancelledAt());
    target.setExpiredAt(source.getExpiredAt());
    target.setCancellationReason(source.getCancellationReason());
    target.setUpdatedAt(source.getUpdatedAt());
  }

  default PaymentRequest toDomain(PaymentRequestJpa value) {
    return PaymentRequest.reconstitute(
        PaymentRequestId.of(value.getId()),
        ApplicationId.of(value.getApplicationId()),
        Money.positive(value.getAmount(), CurrencyCode.of(value.getCurrency())),
        value.getPayerReference(),
        value.getExternalReference(),
        value.getSourceSystem(),
        value.getDescription(),
        value.getPreferredMethod() == null
            ? null
            : PaymentMethod.valueOf(value.getPreferredMethod()),
        value.getReturnUrl(),
        FeeBearer.valueOf(value.getFeeBearer()),
        value.getSubaccountId(),
        PaymentRequestStatus.valueOf(value.getStatus()),
        value.getExpiresAt(),
        value.getCancelledAt(),
        value.getExpiredAt(),
        value.getCancellationReason(),
        value.getCreatedAt(),
        value.getUpdatedAt());
  }

  default PaymentRequestView toView(PaymentRequestJpa value) {
    return new PaymentRequestView(
        value.getId(),
        value.getApplicationId(),
        value.getAmount(),
        value.getCurrency(),
        value.getPayerReference(),
        value.getExternalReference(),
        value.getSourceSystem(),
        value.getDescription(),
        value.getPreferredMethod(),
        value.getReturnUrl(),
        value.getFeeBearer(),
        value.getSubaccountId(),
        value.getStatus(),
        value.getExpiresAt(),
        value.getCancelledAt(),
        value.getExpiredAt(),
        value.getCancellationReason(),
        value.getCreatedAt(),
        value.getUpdatedAt(),
        List.of());
  }
}
