package cm.josias.payment.adapter.inbound.messaging;

import cm.josias.generated.payment.adapter.inbound.messaging.PaymentRequestCancelRequestedEventDTO;
import cm.josias.payment.application.usecase.CancelPaymentRequestFromEventUseCase;
import com.domeni.kapita.kafka.inbound.InboundEventContext;
import com.domeni.kapita.kafka.inbound.InboundEventHandler;
import org.springframework.stereotype.Component;

@Component
public class PaymentRequestCancelRequestedEventHandler
    implements InboundEventHandler<PaymentRequestCancelRequestedEventDTO> {

  private final CancelPaymentRequestFromEventUseCase cancelUseCase;
  private final PaymentInboundEventMapper inboundEventMapper;

  public PaymentRequestCancelRequestedEventHandler(
      CancelPaymentRequestFromEventUseCase cancelUseCase,
      PaymentInboundEventMapper inboundEventMapper) {
    this.cancelUseCase = cancelUseCase;
    this.inboundEventMapper = inboundEventMapper;
  }

  @Override
  public void handle(PaymentRequestCancelRequestedEventDTO payload, InboundEventContext context) {
    cancelUseCase.execute(inboundEventMapper.toCommand(context.eventId(), payload));
  }

  @Override
  public Class<PaymentRequestCancelRequestedEventDTO> payloadType() {
    return PaymentRequestCancelRequestedEventDTO.class;
  }

  @Override
  public String eventType() {
    return "PaymentRequestCancelRequested";
  }
}
