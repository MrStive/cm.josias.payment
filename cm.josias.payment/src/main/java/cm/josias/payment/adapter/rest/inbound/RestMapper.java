package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.dto.AuditLogDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AvailablePaymentMethodDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoUpdateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderUpdateDTO;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.RegisterPaymentProviderUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import cm.josias.payment.application.usecase.UpdatePaymentProviderUseCase;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.AvailablePaymentMethodView;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.application.views.PaymentProviderView;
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
  @Mapping(target = "name", source = "name")
  @Mapping(target = "description", source = "description")
  CreateDemoUseCase.Command toCommand(DemoCreateDTO demoCreateDTO);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "demoId", source = "demoId")
  @Mapping(target = "name", source = "dto.name")
  @Mapping(target = "description", source = "dto.description")
  UpdateDemoUseCase.Command toCommand(UUID demoId, DemoUpdateDTO dto);

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "id", source = "demoId")
  @Mapping(target = "name", source = "name")
  @Mapping(target = "reference", source = "reference")
  @Mapping(target = "description", source = "description")
  DemoDTO fromDomain(DemoView value);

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

  default LocalDateTime toUtcLocalDateTime(Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }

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
