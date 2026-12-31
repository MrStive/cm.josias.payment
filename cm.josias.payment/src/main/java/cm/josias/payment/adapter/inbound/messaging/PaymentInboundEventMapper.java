package cm.josias.payment.adapter.inbound.messaging;

import cm.josias.generated.payment.adapter.inbound.messaging.PaymentRequestCancelRequestedEventDTO;
import cm.josias.payment.application.usecase.CancelPaymentRequestFromEventUseCase;
import org.mapstruct.BeanMapping;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PaymentInboundEventMapper {

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "inboundEventId", source = "inboundEventId")
  @Mapping(target = "applicationId", source = "payload.applicationId")
  @Mapping(target = "paymentRequestId", source = "payload.paymentRequestId")
  @Mapping(target = "requestedBy", source = "payload.requestedBy")
  @Mapping(target = "reason", source = "payload.reason")
  CancelPaymentRequestFromEventUseCase.Command toCommand(
      String inboundEventId, PaymentRequestCancelRequestedEventDTO payload);
}
