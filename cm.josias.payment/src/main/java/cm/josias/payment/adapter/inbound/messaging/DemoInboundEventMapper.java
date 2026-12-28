package cm.josias.payment.adapter.inbound.messaging;

import cm.josias.generated.payment.adapter.inbound.messaging.DemoSyncRequestedEventDTO;
import cm.josias.payment.application.usecase.SyncDemoUseCase;
import org.mapstruct.BeanMapping;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DemoInboundEventMapper {

  @BeanMapping(ignoreByDefault = true)
  @Mapping(target = "demoId", source = "demoId")
  @Mapping(target = "name", source = "name")
  @Mapping(target = "description", source = "description")
  SyncDemoUseCase.Command toCommand(DemoSyncRequestedEventDTO payload);
}
