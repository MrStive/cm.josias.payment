package cm.josias.payment.adapter.inbound.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import cm.josias.generated.payment.adapter.inbound.messaging.DemoSyncRequestedEventDTO;
import cm.josias.payment.application.usecase.SyncDemoUseCase;
import com.domeni.kapita.kafka.inbound.InboundEventContext;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DemoSyncRequestedEventHandlerTest {

  @Mock private SyncDemoUseCase syncDemoUseCase;
  @Mock private DemoInboundEventMapper inboundEventMapper;

  @InjectMocks private DemoSyncRequestedEventHandler handler;

  @Test
  void shouldExposeExpectedEventTypeAndPayloadClass() {
    assertThat(handler.eventType()).isEqualTo("DEMO_SYNC_REQUESTED");
    assertThat(handler.payloadType()).isEqualTo(DemoSyncRequestedEventDTO.class);
  }

  @Test
  void shouldMapPayloadAndDelegateToSyncDemoUseCase() {
    UUID demoId = UUID.randomUUID();
    DemoSyncRequestedEventDTO payload =
        new DemoSyncRequestedEventDTO()
            .demoId(demoId)
            .name("SyncedDemo")
            .description("From inbound");
    SyncDemoUseCase.Command command =
        new SyncDemoUseCase.Command(demoId, "SyncedDemo", "From inbound");
    InboundEventContext context =
        new InboundEventContext("payment.demo.inbound", 0, 42L, "event-1", null, 1);

    given(inboundEventMapper.toCommand(payload)).willReturn(command);

    handler.handle(payload, context);

    then(inboundEventMapper).should().toCommand(payload);
    then(syncDemoUseCase).should().execute(command);
  }
}
