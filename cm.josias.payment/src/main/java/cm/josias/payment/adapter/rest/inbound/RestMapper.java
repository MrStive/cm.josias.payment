package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.dto.AuditLogDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoUpdateDTO;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.DemoView;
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
}
