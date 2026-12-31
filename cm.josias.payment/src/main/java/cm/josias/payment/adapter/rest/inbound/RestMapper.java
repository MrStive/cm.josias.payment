package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.dto.AuditLogDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AvailablePaymentMethodDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentAttemptSummaryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderUpdateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.payment.application.usecase.CancelPaymentRequestUseCase;
import cm.josias.payment.application.usecase.CreatePaymentRequestUseCase;
import cm.josias.payment.application.usecase.RegisterPaymentProviderUseCase;
import cm.josias.payment.application.usecase.UpdatePaymentProviderUseCase;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.AvailablePaymentMethodView;
import cm.josias.payment.application.views.PaymentAttemptSummaryView;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.application.views.StatusHistoryView;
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
}
