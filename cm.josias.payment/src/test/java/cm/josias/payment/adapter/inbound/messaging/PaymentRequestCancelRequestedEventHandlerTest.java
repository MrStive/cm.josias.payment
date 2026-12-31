package cm.josias.payment.adapter.inbound.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import cm.josias.generated.payment.adapter.inbound.messaging.PaymentRequestCancelRequestedEventDTO;
import cm.josias.payment.application.usecase.CancelPaymentRequestFromEventUseCase;
import com.domeni.kapita.kafka.inbound.InboundEventContext;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentRequestCancelRequestedEventHandlerTest {

  @Mock private CancelPaymentRequestFromEventUseCase cancelUseCase;
  @Mock private PaymentInboundEventMapper inboundEventMapper;

  @InjectMocks private PaymentRequestCancelRequestedEventHandler handler;

  @Test
  void shouldExposeExpectedEventTypeAndPayloadClass() {
    assertThat(handler.eventType()).isEqualTo("PaymentRequestCancelRequested");
    assertThat(handler.payloadType()).isEqualTo(PaymentRequestCancelRequestedEventDTO.class);
  }

  @Test
  void shouldMapPayloadAndDelegateToCancelUseCase() {
    UUID requestId = UUID.randomUUID();
    PaymentRequestCancelRequestedEventDTO payload =
        new PaymentRequestCancelRequestedEventDTO()
            .applicationId("APP-ALPHA")
            .paymentRequestId(requestId)
            .requestedBy("USER-1")
            .reason("no longer needed");
    CancelPaymentRequestFromEventUseCase.Command command =
        new CancelPaymentRequestFromEventUseCase.Command(
            "evt-99", "APP-ALPHA", requestId, "USER-1", "no longer needed");
    InboundEventContext context =
        new InboundEventContext("payment.inbound.events", 0, 12L, "evt-99", null, 1);

    given(inboundEventMapper.toCommand("evt-99", payload)).willReturn(command);

    handler.handle(payload, context);

    then(inboundEventMapper).should().toCommand("evt-99", payload);
    then(cancelUseCase).should().execute(command);
  }
}
