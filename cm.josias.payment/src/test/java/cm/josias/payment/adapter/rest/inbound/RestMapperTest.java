package cm.josias.payment.adapter.rest.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoUpdateDTO;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import cm.josias.payment.application.views.DemoView;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class RestMapperTest {

  private final RestMapper mapper = Mappers.getMapper(RestMapper.class);

  @Test
  void shouldMapCreateDtoToCommand() {
    DemoCreateDTO dto = new DemoCreateDTO().name("Alpha").description("Desc");

    CreateDemoUseCase.Command command = mapper.toCommand(dto);

    assertThat(command.name()).isEqualTo("Alpha");
    assertThat(command.description()).isEqualTo("Desc");
  }

  @Test
  void shouldMapUpdateDtoAndPathIdToCommand() {
    UUID id = UUID.randomUUID();
    DemoUpdateDTO dto = new DemoUpdateDTO().name("Beta").description("Updated");

    UpdateDemoUseCase.Command command = mapper.toCommand(id, dto);

    assertThat(command.demoId()).isEqualTo(id);
    assertThat(command.name()).isEqualTo("Beta");
    assertThat(command.description()).isEqualTo("Updated");
  }

  @Test
  void shouldMapViewToDemoDto() {
    UUID id = UUID.randomUUID();
    DemoView view = DemoView.of(id, "Gamma", "DEMO-001", "Details");

    DemoDTO dto = mapper.fromDomain(view);

    assertThat(dto.getId()).isEqualTo(id);
    assertThat(dto.getName()).isEqualTo("Gamma");
    assertThat(dto.getReference()).isEqualTo("DEMO-001");
    assertThat(dto.getDescription()).isEqualTo("Details");
  }
}
