package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.dto.AnomalyResolutionRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AuditLogDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AvailablePaymentMethodDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ElectronicRefundCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCorrectionDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCorrectionRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentReceiptDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentRejectionDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentValidationDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualRefundCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentAttemptSummaryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentEvidenceCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentEvidenceDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentNotificationDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderUpdateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentTransactionDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PendingVerificationSummaryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ReconciliationAnomalyDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ReconciliationRunRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ReconciliationRunSummaryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.RefundConfirmDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.RefundDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.RefundFailDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatementEntryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatementImportRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.TransactionCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.TransactionInitiateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.TransactionReceiptDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.WebhookAckDTO;
import cm.josias.payment.application.usecase.AttachManualPaymentEvidenceUseCase;
import cm.josias.payment.application.usecase.CancelManualPaymentUseCase;
import cm.josias.payment.application.usecase.CancelPaymentRequestUseCase;
import cm.josias.payment.application.usecase.CancelTransactionUseCase;
import cm.josias.payment.application.usecase.ConfirmRefundUseCase;
import cm.josias.payment.application.usecase.CorrectManualPaymentUseCase;
import cm.josias.payment.application.usecase.CreatePaymentRequestUseCase;
import cm.josias.payment.application.usecase.FailRefundUseCase;
import cm.josias.payment.application.usecase.InitiateElectronicPaymentUseCase;
import cm.josias.payment.application.usecase.InitiateElectronicRefundUseCase;
import cm.josias.payment.application.usecase.ReconcileProviderTransactionsUseCase;
import cm.josias.payment.application.usecase.RecordManualPaymentUseCase;
import cm.josias.payment.application.usecase.RecordManualRefundUseCase;
import cm.josias.payment.application.usecase.RegisterPaymentProviderUseCase;
import cm.josias.payment.application.usecase.RejectManualPaymentUseCase;
import cm.josias.payment.application.usecase.ResolveReconciliationAnomalyUseCase;
import cm.josias.payment.application.usecase.UpdatePaymentProviderUseCase;
import cm.josias.payment.application.usecase.ValidateManualPaymentUseCase;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.AvailablePaymentMethodView;
import cm.josias.payment.application.views.ManualPaymentCorrectionView;
import cm.josias.payment.application.views.ManualPaymentReceiptView;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.PaymentAttemptSummaryView;
import cm.josias.payment.application.views.PaymentEvidenceView;
import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.application.views.PendingVerificationSummaryView;
import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.application.views.ReconciliationRunSummaryView;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.application.views.TransactionReceiptView;
import cm.josias.payment.application.views.WebhookAckView;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.mapstruct.BeanMapping;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RestMapper {

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "entityType", source = "entityType")
  @Mapping(target = "entityId", source = "entityId")
  @Mapping(target = "action", source = "action")
  @Mapping(target = "actorReference", source = "actorReference")
  @Mapping(target = "actorType", source = "actorType")
  @Mapping(target = "previousState", source = "previousState")
  @Mapping(target = "newState", source = "newState")
  @Mapping(target = "reason", source = "reason")
  @Mapping(target = "providerReference", source = "providerReference")
  @Mapping(target = "correlationId", source = "correlationId")
  @Mapping(target = "details", source = "details")
  @Mapping(target = "occurredAt", source = "occurredAt")
  AuditLogDTO toAuditLogDto(AuditLogView value);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "entityType", source = "entityType")
  @Mapping(target = "entityId", source = "entityId")
  @Mapping(target = "previousStatus", source = "previousStatus")
  @Mapping(target = "newStatus", source = "newStatus")
  @Mapping(target = "source", source = "source")
  @Mapping(target = "notificationReference", source = "notificationReference")
  @Mapping(target = "reason", source = "reason")
  @Mapping(target = "actorReference", source = "actorReference")
  @Mapping(target = "changedAt", source = "changedAt")
  StatusHistoryDTO toStatusHistoryDto(StatusHistoryView value);

  default LocalDateTime toUtcLocalDateTime(Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "amount", source = "dto.amount")
  @Mapping(target = "currency", source = "dto.currency")
  @Mapping(target = "payerReference", source = "dto.payerReference")
  @Mapping(target = "externalReference", source = "dto.externalReference")
  @Mapping(target = "sourceSystem", source = "dto.sourceSystem")
  @Mapping(target = "description", source = "dto.description")
  @Mapping(target = "preferredMethod", source = "dto.preferredMethod")
  @Mapping(target = "returnUrl", source = "dto.returnUrl")
  @Mapping(target = "feeBearer", source = "dto.feeBearer")
  @Mapping(target = "subaccountId", source = "dto.subaccountId")
  @Mapping(target = "expiresAt", source = "dto.expiresAt")
  CreatePaymentRequestUseCase.Command toCommand(String idempotencyKey, PaymentRequestCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "requestId", source = "requestId")
  @Mapping(target = "reason", source = "dto.reason")
  @Mapping(target = "requestedBy", source = "dto.requestedBy")
  CancelPaymentRequestUseCase.Command toCommand(
      String idempotencyKey, UUID requestId, PaymentRequestCancelDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "payerReference", source = "payerReference")
  @Mapping(target = "externalReference", source = "externalReference")
  @Mapping(target = "sourceSystem", source = "sourceSystem")
  @Mapping(target = "description", source = "description")
  @Mapping(target = "preferredMethod", source = "preferredMethod")
  @Mapping(target = "returnUrl", source = "returnUrl")
  @Mapping(target = "feeBearer", source = "feeBearer")
  @Mapping(target = "subaccountId", source = "subaccountId")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "expiresAt", source = "expiresAt")
  @Mapping(target = "cancelledAt", source = "cancelledAt")
  @Mapping(target = "expiredAt", source = "expiredAt")
  @Mapping(target = "cancellationReason", source = "cancellationReason")
  @Mapping(target = "createdAt", source = "createdAt")
  @Mapping(target = "updatedAt", source = "updatedAt")
  @Mapping(target = "attempts", source = "attempts")
  PaymentRequestDTO toPaymentRequestDto(PaymentRequestView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "transactionId", source = "transactionId")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "paymentMethod", source = "paymentMethod")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "initiatedAt", source = "initiatedAt")
  @Mapping(target = "confirmedAt", source = "confirmedAt")
  PaymentAttemptSummaryDTO toAttemptSummaryDto(PaymentAttemptSummaryView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "code", source = "dto.code")
  @Mapping(target = "name", source = "dto.name")
  @Mapping(target = "providerType", source = "dto.providerType")
  @Mapping(target = "environment", source = "dto.environment")
  @Mapping(target = "baseUrl", source = "dto.baseUrl")
  @Mapping(target = "configurationReference", source = "dto.configurationReference")
  @Mapping(target = "authMechanism", source = "dto.authMechanism")
  @Mapping(target = "supportedMethods", source = "dto.supportedMethods")
  @Mapping(target = "supportedCurrencies", source = "dto.supportedCurrencies")
  @Mapping(target = "active", source = "dto.active")
  @Mapping(target = "supportsRefund", source = "dto.supportsRefund")
  @Mapping(target = "supportsStatusCheck", source = "dto.supportsStatusCheck")
  @Mapping(target = "supportsSubaccountSplit", source = "dto.supportsSubaccountSplit")
  @Mapping(target = "minAmount", source = "dto.minAmount")
  @Mapping(target = "maxAmount", source = "dto.maxAmount")
  RegisterPaymentProviderUseCase.Command toCommand(
      String idempotencyKey, PaymentProviderCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "providerId", source = "providerId")
  @Mapping(target = "name", source = "dto.name")
  @Mapping(target = "baseUrl", source = "dto.baseUrl")
  @Mapping(target = "configurationReference", source = "dto.configurationReference")
  @Mapping(target = "authMechanism", source = "dto.authMechanism")
  @Mapping(target = "supportedMethods", source = "dto.supportedMethods")
  @Mapping(target = "supportedCurrencies", source = "dto.supportedCurrencies")
  @Mapping(target = "supportsRefund", source = "dto.supportsRefund")
  @Mapping(target = "supportsStatusCheck", source = "dto.supportsStatusCheck")
  @Mapping(target = "supportsSubaccountSplit", source = "dto.supportsSubaccountSplit")
  @Mapping(target = "minAmount", source = "dto.minAmount")
  @Mapping(target = "maxAmount", source = "dto.maxAmount")
  @Mapping(target = "reason", source = "dto.reason")
  UpdatePaymentProviderUseCase.Command toCommand(UUID providerId, PaymentProviderUpdateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "code", source = "code")
  @Mapping(target = "name", source = "name")
  @Mapping(target = "providerType", source = "providerType")
  @Mapping(target = "environment", source = "environment")
  @Mapping(target = "active", source = "active")
  @Mapping(target = "baseUrl", source = "baseUrl")
  @Mapping(target = "configurationReference", source = "configurationReference")
  @Mapping(target = "authMechanism", source = "authMechanism")
  @Mapping(target = "supportedMethods", source = "supportedMethods")
  @Mapping(target = "supportedCurrencies", source = "supportedCurrencies")
  @Mapping(target = "supportsRefund", source = "supportsRefund")
  @Mapping(target = "supportsStatusCheck", source = "supportsStatusCheck")
  @Mapping(target = "supportsSubaccountSplit", source = "supportsSubaccountSplit")
  @Mapping(target = "minAmount", source = "minAmount")
  @Mapping(target = "maxAmount", source = "maxAmount")
  @Mapping(target = "createdAt", source = "createdAt")
  @Mapping(target = "updatedAt", source = "updatedAt")
  PaymentProviderDTO toProviderDto(PaymentProviderView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "paymentMethod", source = "paymentMethod")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "supportsRefund", source = "supportsRefund")
  @Mapping(target = "supportsStatusCheck", source = "supportsStatusCheck")
  @Mapping(target = "supportsSubaccountSplit", source = "supportsSubaccountSplit")
  @Mapping(target = "minAmount", source = "minAmount")
  @Mapping(target = "maxAmount", source = "maxAmount")
  AvailablePaymentMethodDTO toAvailablePaymentMethodDto(AvailablePaymentMethodView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "requestId", source = "requestId")
  @Mapping(target = "paymentMethod", source = "dto.paymentMethod")
  @Mapping(target = "providerCode", source = "dto.providerCode")
  @Mapping(target = "payerEmail", source = "dto.payerEmail")
  @Mapping(target = "payerPhoneNumber", source = "dto.payerPhoneNumber")
  @Mapping(target = "payerName", source = "dto.payerName")
  @Mapping(target = "countryCode", source = "dto.countryCode")
  @Mapping(target = "redirectUrl", source = "dto.redirectUrl")
  InitiateElectronicPaymentUseCase.Command toCommand(
      UUID requestId, String idempotencyKey, TransactionInitiateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "transactionId", source = "transactionId")
  @Mapping(target = "reason", source = "dto.reason")
  @Mapping(target = "requestedBy", source = "dto.requestedBy")
  CancelTransactionUseCase.Command toCommand(
      String idempotencyKey, UUID transactionId, TransactionCancelDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "paymentRequestId", source = "paymentRequestId")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "providerEnvironment", source = "providerEnvironment")
  @Mapping(target = "providerTransactionId", source = "providerTransactionId")
  @Mapping(target = "providerReference", source = "providerReference")
  @Mapping(target = "paymentMethod", source = "paymentMethod")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "providerFeeAmount", source = "providerFeeAmount")
  @Mapping(target = "redirectUrl", source = "redirectUrl")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "uncertain", source = "uncertain")
  @Mapping(target = "failureCode", source = "failureCode")
  @Mapping(target = "failureReason", source = "failureReason")
  @Mapping(target = "initiatedAt", source = "initiatedAt")
  @Mapping(target = "confirmedAt", source = "confirmedAt")
  @Mapping(target = "expiresAt", source = "expiresAt")
  @Mapping(target = "updatedAt", source = "updatedAt")
  PaymentTransactionDTO toTransactionDto(PaymentTransactionView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "transactionId", source = "transactionId")
  @Mapping(target = "paymentRequestId", source = "paymentRequestId")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "externalReference", source = "externalReference")
  @Mapping(target = "payerReference", source = "payerReference")
  @Mapping(target = "paymentMethod", source = "paymentMethod")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "providerReference", source = "providerReference")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "providerFeeAmount", source = "providerFeeAmount")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "initiatedAt", source = "initiatedAt")
  @Mapping(target = "confirmedAt", source = "confirmedAt")
  TransactionReceiptDTO toReceiptDto(TransactionReceiptView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "notificationId", source = "notificationId")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "transactionId", source = "transactionId")
  @Mapping(target = "receivedAt", source = "receivedAt")
  WebhookAckDTO toWebhookAckDto(WebhookAckView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "providerEnvironment", source = "providerEnvironment")
  @Mapping(target = "providerEventId", source = "providerEventId")
  @Mapping(target = "eventType", source = "eventType")
  @Mapping(target = "providerTransactionId", source = "providerTransactionId")
  @Mapping(target = "providerReference", source = "providerReference")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "transactionId", source = "transactionId")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "reportedStatus", source = "reportedStatus")
  @Mapping(target = "reportedAmount", source = "reportedAmount")
  @Mapping(target = "reportedCurrency", source = "reportedCurrency")
  @Mapping(target = "authenticated", source = "authenticated")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "failureReason", source = "failureReason")
  @Mapping(target = "attempts", source = "attempts")
  @Mapping(target = "receivedAt", source = "receivedAt")
  @Mapping(target = "processedAt", source = "processedAt")
  @Mapping(target = "updatedAt", source = "updatedAt")
  PaymentNotificationDTO toNotificationDto(PaymentNotificationView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "fileReference", source = "fileReference")
  @Mapping(target = "fileType", source = "fileType")
  @Mapping(target = "uploadedBy", source = "uploadedBy")
  RecordManualPaymentUseCase.EvidenceInput toEvidenceInput(PaymentEvidenceCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "amount", source = "dto.amount")
  @Mapping(target = "currency", source = "dto.currency")
  @Mapping(target = "paymentMethod", source = "dto.paymentMethod")
  @Mapping(target = "payerReference", source = "dto.payerReference")
  @Mapping(target = "externalReference", source = "dto.externalReference")
  @Mapping(target = "sourceSystem", source = "dto.sourceSystem")
  @Mapping(target = "externalTransferReference", source = "dto.externalTransferReference")
  @Mapping(target = "recordedBy", source = "dto.recordedBy")
  @Mapping(target = "receivedAt", source = "dto.receivedAt")
  @Mapping(target = "description", source = "dto.description")
  @Mapping(target = "requiresValidation", source = "dto.requiresValidation")
  @Mapping(target = "evidences", source = "dto.evidences")
  RecordManualPaymentUseCase.Command toCommand(String idempotencyKey, ManualPaymentCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "validatedBy", source = "dto.validatedBy")
  @Mapping(target = "reason", source = "dto.reason")
  ValidateManualPaymentUseCase.Command toCommand(
      String idempotencyKey, UUID manualPaymentId, ManualPaymentValidationDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "rejectedBy", source = "dto.rejectedBy")
  @Mapping(target = "reason", source = "dto.reason")
  RejectManualPaymentUseCase.Command toCommand(
      String idempotencyKey, UUID manualPaymentId, ManualPaymentRejectionDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "correctedBy", source = "dto.correctedBy")
  @Mapping(target = "reason", source = "dto.reason")
  @Mapping(target = "amount", source = "dto.amount")
  @Mapping(target = "currency", source = "dto.currency")
  @Mapping(target = "paymentMethod", source = "dto.paymentMethod")
  @Mapping(target = "payerReference", source = "dto.payerReference")
  @Mapping(target = "externalReference", source = "dto.externalReference")
  @Mapping(target = "externalTransferReference", source = "dto.externalTransferReference")
  @Mapping(target = "receivedAt", source = "dto.receivedAt")
  @Mapping(target = "description", source = "dto.description")
  CorrectManualPaymentUseCase.Command toCommand(
      String idempotencyKey, UUID manualPaymentId, ManualPaymentCorrectionRequestDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "cancelledBy", source = "dto.cancelledBy")
  @Mapping(target = "reason", source = "dto.reason")
  CancelManualPaymentUseCase.Command toCommand(
      String idempotencyKey, UUID manualPaymentId, ManualPaymentCancelDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "fileReference", source = "dto.fileReference")
  @Mapping(target = "fileType", source = "dto.fileType")
  @Mapping(target = "uploadedBy", source = "dto.uploadedBy")
  AttachManualPaymentEvidenceUseCase.Command toCommand(
      UUID manualPaymentId, PaymentEvidenceCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "paymentMethod", source = "paymentMethod")
  @Mapping(target = "payerReference", source = "payerReference")
  @Mapping(target = "externalReference", source = "externalReference")
  @Mapping(target = "sourceSystem", source = "sourceSystem")
  @Mapping(target = "externalTransferReference", source = "externalTransferReference")
  @Mapping(target = "recordedBy", source = "recordedBy")
  @Mapping(target = "receivedAt", source = "receivedAt")
  @Mapping(target = "recordedAt", source = "recordedAt")
  @Mapping(target = "description", source = "description")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "potentialDuplicate", source = "potentialDuplicate")
  @Mapping(target = "duplicateWarning", source = "duplicateWarning")
  @Mapping(target = "validatedBy", source = "validatedBy")
  @Mapping(target = "validatedAt", source = "validatedAt")
  @Mapping(target = "rejectedBy", source = "rejectedBy")
  @Mapping(target = "rejectedAt", source = "rejectedAt")
  @Mapping(target = "rejectionReason", source = "rejectionReason")
  @Mapping(target = "cancelledBy", source = "cancelledBy")
  @Mapping(target = "cancelledAt", source = "cancelledAt")
  @Mapping(target = "cancellationReason", source = "cancellationReason")
  @Mapping(target = "updatedAt", source = "updatedAt")
  ManualPaymentDTO toManualPaymentDto(ManualPaymentView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "entityType", source = "entityType")
  @Mapping(target = "entityId", source = "entityId")
  @Mapping(target = "fileReference", source = "fileReference")
  @Mapping(target = "fileType", source = "fileType")
  @Mapping(target = "uploadedBy", source = "uploadedBy")
  @Mapping(target = "uploadedAt", source = "uploadedAt")
  PaymentEvidenceDTO toEvidenceDto(PaymentEvidenceView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "reason", source = "reason")
  @Mapping(target = "correctedBy", source = "correctedBy")
  @Mapping(target = "previousValues", source = "previousValues")
  @Mapping(target = "newValues", source = "newValues")
  @Mapping(target = "correctedAt", source = "correctedAt")
  ManualPaymentCorrectionDTO toCorrectionDto(ManualPaymentCorrectionView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "manualPaymentId", source = "manualPaymentId")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "externalReference", source = "externalReference")
  @Mapping(target = "externalTransferReference", source = "externalTransferReference")
  @Mapping(target = "payerReference", source = "payerReference")
  @Mapping(target = "paymentMethod", source = "paymentMethod")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "recordedBy", source = "recordedBy")
  @Mapping(target = "receivedAt", source = "receivedAt")
  @Mapping(target = "recordedAt", source = "recordedAt")
  @Mapping(target = "validatedAt", source = "validatedAt")
  ManualPaymentReceiptDTO toManualPaymentReceiptDto(ManualPaymentReceiptView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "fileReference", source = "fileReference")
  @Mapping(target = "fileType", source = "fileType")
  @Mapping(target = "uploadedBy", source = "uploadedBy")
  RecordManualRefundUseCase.EvidenceInput toRefundEvidenceInput(PaymentEvidenceCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "transactionId", source = "dto.transactionId")
  @Mapping(target = "amount", source = "dto.amount")
  @Mapping(target = "currency", source = "dto.currency")
  @Mapping(target = "reason", source = "dto.reason")
  @Mapping(target = "requestedBy", source = "dto.requestedBy")
  InitiateElectronicRefundUseCase.Command toCommand(
      String idempotencyKey, ElectronicRefundCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "originalPaymentType", source = "dto.originalPaymentType")
  @Mapping(target = "originalPaymentId", source = "dto.originalPaymentId")
  @Mapping(target = "amount", source = "dto.amount")
  @Mapping(target = "currency", source = "dto.currency")
  @Mapping(target = "refundMethod", source = "dto.refundMethod")
  @Mapping(target = "reason", source = "dto.reason")
  @Mapping(target = "requestedBy", source = "dto.requestedBy")
  @Mapping(target = "confirmed", source = "dto.confirmed")
  @Mapping(target = "evidence", source = "dto.evidence")
  RecordManualRefundUseCase.Command toCommand(String idempotencyKey, ManualRefundCreateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "refundId", source = "refundId")
  @Mapping(target = "providerRefundId", source = "dto.providerRefundId")
  @Mapping(target = "reason", source = "dto.reason")
  ConfirmRefundUseCase.Command toCommand(
      String idempotencyKey, UUID refundId, RefundConfirmDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "idempotencyKey", source = "idempotencyKey")
  @Mapping(target = "refundId", source = "refundId")
  @Mapping(target = "providerRefundId", source = "dto.providerRefundId")
  @Mapping(target = "failureCode", source = "dto.failureCode")
  @Mapping(target = "failureReason", source = "dto.failureReason")
  FailRefundUseCase.Command toCommand(String idempotencyKey, UUID refundId, RefundFailDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "originalPaymentType", source = "originalPaymentType")
  @Mapping(target = "originalPaymentId", source = "originalPaymentId")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "executionMode", source = "executionMode")
  @Mapping(target = "refundMethod", source = "refundMethod")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "providerEnvironment", source = "providerEnvironment")
  @Mapping(target = "providerRefundId", source = "providerRefundId")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "reason", source = "reason")
  @Mapping(target = "requestedBy", source = "requestedBy")
  @Mapping(target = "status", source = "status")
  @Mapping(target = "uncertain", source = "uncertain")
  @Mapping(target = "failureCode", source = "failureCode")
  @Mapping(target = "failureReason", source = "failureReason")
  @Mapping(target = "requestedAt", source = "requestedAt")
  @Mapping(target = "confirmedAt", source = "confirmedAt")
  @Mapping(target = "updatedAt", source = "updatedAt")
  RefundDTO toRefundDto(RefundView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "from", source = "from")
  @Mapping(target = "to", source = "to")
  @Mapping(target = "currency", source = "currency")
  ReconcileProviderTransactionsUseCase.RunApiCommand toRunApiCommand(
      ReconciliationRunRequestDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "providerTransactionId", source = "providerTransactionId")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "amount", source = "amount")
  @Mapping(target = "currency", source = "currency")
  @Mapping(target = "status", source = "status")
  ReconcileProviderTransactionsUseCase.EntryInput toStatementEntryInput(StatementEntryDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "from", source = "from")
  @Mapping(target = "to", source = "to")
  @Mapping(target = "entries", source = "entries")
  @Mapping(target = "csvContent", source = "csvContent")
  ReconcileProviderTransactionsUseCase.ImportCommand toImportCommand(StatementImportRequestDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "anomalyId", source = "anomalyId")
  @Mapping(target = "action", source = "dto.action")
  @Mapping(target = "actor", source = "dto.actor")
  @Mapping(target = "notes", source = "dto.notes")
  ResolveReconciliationAnomalyUseCase.Command toCommand(
      UUID anomalyId, AnomalyResolutionRequestDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "id")
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "providerEnvironment", source = "providerEnvironment")
  @Mapping(target = "applicationId", source = "applicationId")
  @Mapping(target = "transactionId", source = "transactionId")
  @Mapping(target = "internalReference", source = "internalReference")
  @Mapping(target = "providerTransactionId", source = "providerTransactionId")
  @Mapping(target = "anomalyType", source = "anomalyType")
  @Mapping(target = "source", source = "source")
  @Mapping(target = "expectedAmount", source = "expectedAmount")
  @Mapping(target = "expectedCurrency", source = "expectedCurrency")
  @Mapping(target = "providerAmount", source = "providerAmount")
  @Mapping(target = "providerCurrency", source = "providerCurrency")
  @Mapping(target = "internalStatus", source = "internalStatus")
  @Mapping(target = "providerStatus", source = "providerStatus")
  @Mapping(target = "details", source = "details")
  @Mapping(target = "resolutionStatus", source = "resolutionStatus")
  @Mapping(target = "resolvedBy", source = "resolvedBy")
  @Mapping(target = "resolutionNotes", source = "resolutionNotes")
  @Mapping(target = "detectedAt", source = "detectedAt")
  @Mapping(target = "resolvedAt", source = "resolvedAt")
  @Mapping(target = "updatedAt", source = "updatedAt")
  ReconciliationAnomalyDTO toAnomalyDto(ReconciliationAnomalyView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "providerCode", source = "providerCode")
  @Mapping(target = "source", source = "source")
  @Mapping(target = "checkedInternalCount", source = "checkedInternalCount")
  @Mapping(target = "checkedProviderCount", source = "checkedProviderCount")
  @Mapping(target = "anomaliesDetected", source = "anomaliesDetected")
  @Mapping(target = "anomalyIds", source = "anomalyIds")
  ReconciliationRunSummaryDTO toRunSummaryDto(ReconciliationRunSummaryView view);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "checkedCount", source = "checkedCount")
  @Mapping(target = "succeededCount", source = "succeededCount")
  @Mapping(target = "failedCount", source = "failedCount")
  @Mapping(target = "stillPendingCount", source = "stillPendingCount")
  @Mapping(target = "anomaliesDetected", source = "anomaliesDetected")
  PendingVerificationSummaryDTO toPendingSummaryDto(PendingVerificationSummaryView view);
}
