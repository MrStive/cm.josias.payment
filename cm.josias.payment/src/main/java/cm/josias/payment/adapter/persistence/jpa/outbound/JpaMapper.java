package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.PaymentAttemptSummaryView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundStatus;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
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

  default PaymentTransactionJpa fromDomain(PaymentTransaction source) {
    PaymentTransactionJpa jpa = new PaymentTransactionJpa();
    jpa.setId(source.getId().value());
    jpa.setPaymentRequestId(source.getPaymentRequestId().value());
    jpa.setApplicationId(source.getApplicationId().value());
    jpa.setInternalReference(source.getInternalReference());
    jpa.setProviderCode(source.getProviderCode().value());
    jpa.setProviderEnvironment(source.getProviderEnvironment().name());
    jpa.setPaymentMethod(source.getPaymentMethod().name());
    jpa.setAmount(source.getAmount().amount());
    jpa.setCurrency(source.getAmount().currency().value());
    jpa.setInitiatedAt(source.getInitiatedAt());
    jpa.setExpiresAt(source.getExpiresAt());
    updateFromDomain(source, jpa);
    return jpa;
  }

  default void updateFromDomain(PaymentTransaction source, PaymentTransactionJpa target) {
    target.setProviderTransactionId(source.getProviderTransactionId());
    target.setProviderReference(source.getProviderReference());
    target.setProviderFeeAmount(source.getProviderFeeAmount());
    target.setRedirectUrl(source.getRedirectUrl());
    target.setStatus(source.getStatus().name());
    target.setUncertain(source.isUncertain());
    target.setFailureCode(source.getFailureCode());
    target.setFailureReason(source.getFailureReason());
    target.setConfirmedAt(source.getConfirmedAt());
    target.setUpdatedAt(source.getUpdatedAt());
  }

  default PaymentTransaction toDomain(PaymentTransactionJpa value) {
    return PaymentTransaction.reconstitute(
        PaymentTransactionId.of(value.getId()),
        PaymentRequestId.of(value.getPaymentRequestId()),
        ApplicationId.of(value.getApplicationId()),
        value.getInternalReference(),
        ProviderCode.of(value.getProviderCode()),
        ProviderEnvironment.valueOf(value.getProviderEnvironment()),
        value.getProviderTransactionId(),
        value.getProviderReference(),
        PaymentMethod.valueOf(value.getPaymentMethod()),
        Money.positive(value.getAmount(), CurrencyCode.of(value.getCurrency())),
        value.getProviderFeeAmount(),
        value.getRedirectUrl(),
        TransactionStatus.valueOf(value.getStatus()),
        value.isUncertain(),
        value.getFailureCode(),
        value.getFailureReason(),
        value.getInitiatedAt(),
        value.getConfirmedAt(),
        value.getExpiresAt(),
        value.getUpdatedAt());
  }

  default PaymentTransactionView toView(PaymentTransactionJpa value) {
    return new PaymentTransactionView(
        value.getId(),
        value.getPaymentRequestId(),
        value.getApplicationId(),
        value.getInternalReference(),
        value.getProviderCode(),
        value.getProviderEnvironment(),
        value.getProviderTransactionId(),
        value.getProviderReference(),
        value.getPaymentMethod(),
        value.getAmount(),
        value.getCurrency(),
        value.getProviderFeeAmount(),
        value.getRedirectUrl(),
        value.getStatus(),
        value.isUncertain(),
        value.getFailureCode(),
        value.getFailureReason(),
        value.getInitiatedAt(),
        value.getConfirmedAt(),
        value.getExpiresAt(),
        value.getUpdatedAt());
  }

  default PaymentAttemptSummaryView toAttemptSummaryView(PaymentTransactionJpa value) {
    return new PaymentAttemptSummaryView(
        value.getId(),
        value.getInternalReference(),
        value.getPaymentMethod(),
        value.getProviderCode(),
        value.getAmount(),
        value.getCurrency(),
        value.getStatus(),
        value.getInitiatedAt(),
        value.getConfirmedAt());
  }

  default ManualPaymentJpa fromDomain(ManualPayment source) {
    ManualPaymentJpa jpa = new ManualPaymentJpa();
    jpa.setId(source.getId().value());
    jpa.setApplicationId(source.getApplicationId().value());
    jpa.setSourceSystem(source.getSourceSystem() == null ? null : source.getSourceSystem().value());
    jpa.setRecordedBy(source.getRecordedBy().value());
    jpa.setRecordedAt(source.getRecordedAt());
    jpa.setPotentialDuplicate(source.isPotentialDuplicate());
    jpa.setDuplicateWarning(source.getDuplicateWarning());
    updateFromDomain(source, jpa);
    return jpa;
  }

  default void updateFromDomain(ManualPayment source, ManualPaymentJpa target) {
    target.setAmount(source.getAmount().amount());
    target.setCurrency(source.getAmount().currency().value());
    target.setPaymentMethod(source.getPaymentMethod().name());
    target.setPayerReference(source.getPayerReference().value());
    target.setExternalReference(source.getExternalReference().value());
    target.setExternalTransferReference(
        source.getExternalTransferReference() == null
            ? null
            : source.getExternalTransferReference().value());
    target.setReceivedAt(source.getReceivedAt());
    target.setDescription(source.getDescription() == null ? null : source.getDescription().value());
    target.setStatus(source.getStatus().name());
    target.setValidatedBy(source.getValidatedBy() == null ? null : source.getValidatedBy().value());
    target.setValidatedAt(source.getValidatedAt());
    target.setRejectedBy(source.getRejectedBy() == null ? null : source.getRejectedBy().value());
    target.setRejectedAt(source.getRejectedAt());
    target.setRejectionReason(
        source.getRejectionReason() == null ? null : source.getRejectionReason().value());
    target.setCancelledBy(source.getCancelledBy() == null ? null : source.getCancelledBy().value());
    target.setCancelledAt(source.getCancelledAt());
    target.setCancellationReason(
        source.getCancellationReason() == null ? null : source.getCancellationReason().value());
    target.setUpdatedAt(source.getUpdatedAt());
  }

  default ManualPayment toDomain(ManualPaymentJpa value) {
    return ManualPayment.reconstitute(
        ManualPaymentId.of(value.getId()),
        ApplicationId.of(value.getApplicationId()),
        Money.positive(value.getAmount(), CurrencyCode.of(value.getCurrency())),
        PaymentMethod.valueOf(value.getPaymentMethod()),
        value.getPayerReference(),
        value.getExternalReference(),
        value.getSourceSystem(),
        value.getExternalTransferReference(),
        value.getRecordedBy(),
        value.getReceivedAt(),
        value.getRecordedAt(),
        value.getDescription(),
        ManualPaymentStatus.valueOf(value.getStatus()),
        value.isPotentialDuplicate(),
        value.getDuplicateWarning(),
        value.getValidatedBy(),
        value.getValidatedAt(),
        value.getRejectedBy(),
        value.getRejectedAt(),
        value.getRejectionReason(),
        value.getCancelledBy(),
        value.getCancelledAt(),
        value.getCancellationReason(),
        value.getUpdatedAt());
  }

  default ManualPaymentView toView(ManualPaymentJpa value) {
    return new ManualPaymentView(
        value.getId(),
        value.getApplicationId(),
        value.getAmount(),
        value.getCurrency(),
        value.getPaymentMethod(),
        value.getPayerReference(),
        value.getExternalReference(),
        value.getSourceSystem(),
        value.getExternalTransferReference(),
        value.getRecordedBy(),
        value.getReceivedAt(),
        value.getRecordedAt(),
        value.getDescription(),
        value.getStatus(),
        value.isPotentialDuplicate(),
        value.getDuplicateWarning(),
        value.getValidatedBy(),
        value.getValidatedAt(),
        value.getRejectedBy(),
        value.getRejectedAt(),
        value.getRejectionReason(),
        value.getCancelledBy(),
        value.getCancelledAt(),
        value.getCancellationReason(),
        value.getUpdatedAt());
  }

  default RefundJpa fromDomain(Refund source) {
    RefundJpa jpa = new RefundJpa();
    jpa.setId(source.getId().value());
    jpa.setApplicationId(source.getApplicationId().value());
    jpa.setOriginalPaymentType(source.getOriginalPaymentType().name());
    jpa.setOriginalPaymentId(source.getOriginalPaymentId());
    jpa.setInternalReference(source.getInternalReference());
    jpa.setExecutionMode(source.getExecutionMode().name());
    jpa.setRefundMethod(source.getRefundMethod().name());
    jpa.setProviderCode(source.getProviderCode() == null ? null : source.getProviderCode().value());
    jpa.setProviderEnvironment(
        source.getProviderEnvironment() == null ? null : source.getProviderEnvironment().name());
    jpa.setAmount(source.getAmount().amount());
    jpa.setCurrency(source.getAmount().currency().value());
    jpa.setReason(source.getReason().value());
    jpa.setRequestedBy(source.getRequestedBy().value());
    jpa.setRequestedAt(source.getRequestedAt());
    updateFromDomain(source, jpa);
    return jpa;
  }

  default void updateFromDomain(Refund source, RefundJpa target) {
    target.setProviderRefundId(source.getProviderRefundId());
    target.setStatus(source.getStatus().name());
    target.setUncertain(source.isUncertain());
    target.setFailureCode(source.getFailureCode());
    target.setFailureReason(source.getFailureReason());
    target.setConfirmedAt(source.getConfirmedAt());
    target.setUpdatedAt(source.getUpdatedAt());
  }

  default Refund toDomain(RefundJpa value) {
    return Refund.reconstitute(
        RefundId.of(value.getId()),
        ApplicationId.of(value.getApplicationId()),
        PaymentEntityType.valueOf(value.getOriginalPaymentType()),
        value.getOriginalPaymentId(),
        value.getInternalReference(),
        RefundExecutionMode.valueOf(value.getExecutionMode()),
        PaymentMethod.valueOf(value.getRefundMethod()),
        value.getProviderCode() == null ? null : ProviderCode.of(value.getProviderCode()),
        value.getProviderEnvironment() == null
            ? null
            : ProviderEnvironment.valueOf(value.getProviderEnvironment()),
        value.getProviderRefundId(),
        Money.positive(value.getAmount(), CurrencyCode.of(value.getCurrency())),
        value.getReason(),
        value.getRequestedBy(),
        RefundStatus.valueOf(value.getStatus()),
        value.isUncertain(),
        value.getFailureCode(),
        value.getFailureReason(),
        value.getRequestedAt(),
        value.getConfirmedAt(),
        value.getUpdatedAt());
  }

  default RefundView toView(RefundJpa value) {
    return new RefundView(
        value.getId(),
        value.getApplicationId(),
        value.getOriginalPaymentType(),
        value.getOriginalPaymentId(),
        value.getInternalReference(),
        value.getExecutionMode(),
        value.getRefundMethod(),
        value.getProviderCode(),
        value.getProviderEnvironment(),
        value.getProviderRefundId(),
        value.getAmount(),
        value.getCurrency(),
        value.getReason(),
        value.getRequestedBy(),
        value.getStatus(),
        value.isUncertain(),
        value.getFailureCode(),
        value.getFailureReason(),
        value.getRequestedAt(),
        value.getConfirmedAt(),
        value.getUpdatedAt());
  }
}
