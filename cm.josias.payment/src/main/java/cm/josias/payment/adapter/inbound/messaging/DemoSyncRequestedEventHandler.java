package cm.josias.payment.adapter.inbound.messaging;

import cm.josias.generated.payment.adapter.inbound.messaging.DemoSyncRequestedEventDTO;
import cm.josias.payment.application.usecase.SyncDemoUseCase;
import com.domeni.kapita.kafka.inbound.InboundEventContext;
import com.domeni.kapita.kafka.inbound.InboundEventHandler;
import org.springframework.stereotype.Component;

@Component
public class DemoSyncRequestedEventHandler
    implements InboundEventHandler<DemoSyncRequestedEventDTO> {

  private final SyncDemoUseCase syncDemoUseCase;
  private final DemoInboundEventMapper inboundEventMapper;

  public DemoSyncRequestedEventHandler(
      SyncDemoUseCase syncDemoUseCase, DemoInboundEventMapper inboundEventMapper) {
    this.syncDemoUseCase = syncDemoUseCase;
    this.inboundEventMapper = inboundEventMapper;
  }

  @Override
  public void handle(DemoSyncRequestedEventDTO payload, InboundEventContext context) {
    syncDemoUseCase.execute(inboundEventMapper.toCommand(payload));
  }

  @Override
  public Class<DemoSyncRequestedEventDTO> payloadType() {
    return DemoSyncRequestedEventDTO.class;
  }

  @Override
  public String eventType() {
    return "DEMO_SYNC_REQUESTED";
  }
}
