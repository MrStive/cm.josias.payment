package cm.josias.payment.adapter.inbound.messaging;

import cm.josias.generated.payment.adapter.inbound.messaging.DemoSyncRequestedEventDTO;
import cm.josias.payment.application.usecase.SyncDemoUseCase;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-12-23T13:13:43+0100",
    comments = "version: 1.6.3, compiler: IncrementalProcessingEnvironment from gradle-java-compiler-worker-9.5.1.jar, environment: Java 25 (Eclipse Adoptium)"
)
@Component
public class DemoInboundEventMapperImpl implements DemoInboundEventMapper {

    @Override
    public SyncDemoUseCase.Command toCommand(DemoSyncRequestedEventDTO payload) {
        if ( payload == null ) {
            return null;
        }

        UUID demoId = null;
        String name = null;
        String description = null;

        demoId = payload.getDemoId();
        name = payload.getName();
        description = payload.getDescription();

        SyncDemoUseCase.Command command = new SyncDemoUseCase.Command( demoId, name, description );

        return command;
    }
}
