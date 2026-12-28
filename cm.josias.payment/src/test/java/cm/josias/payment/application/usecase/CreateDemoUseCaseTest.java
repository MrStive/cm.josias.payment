package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoAlreadyExistsException;
import cm.josias.payment.domain.demo.DemoName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CreateDemoUseCaseTest {

  private final ReferenceGenerator referenceGenerator = mock(ReferenceGenerator.class);
  private final DemoRepository demoRepository = mock(DemoRepository.class);
  private final DomainEventPublisher domainEventPublisher = mock(DomainEventPublisher.class);
  private CreateDemoUseCase objectUnderTest;

  @BeforeEach
  void setUp() {
    objectUnderTest =
        new CreateDemoUseCase(referenceGenerator, demoRepository, domainEventPublisher);
  }

  @Test
  void executePersistsDemoWithGeneratedReferenceAndPublishesCreatedEvent() {
    given(referenceGenerator.generateForDemo()).willReturn("ABC12345");
    given(demoRepository.existsByName(DemoName.from("demo name"))).willReturn(false);

    DemoView result =
        objectUnderTest.execute(new CreateDemoUseCase.Command("demo name", "description"));

    ArgumentCaptor<Demo> demoCaptor = ArgumentCaptor.forClass(Demo.class);
    verify(demoRepository).insert(demoCaptor.capture());
    Demo saved = demoCaptor.getValue();
    assertThat(saved.getName().value()).isEqualTo("demo name");
    assertThat(saved.getReference().value()).isEqualTo("DEMO-ABC12345");
    assertThat(saved.getDescription().value()).isEqualTo("description");
    verify(domainEventPublisher).publishDemoCreatedEvent(saved.toCreatedEvent());

    assertThat(result.getDemoId()).isEqualTo(saved.getId().value());
    assertThat(result.getName()).isEqualTo("demo name");
    assertThat(result.getReference()).isEqualTo("DEMO-ABC12345");
    assertThat(result.getDescription()).isEqualTo("description");
  }

  @Test
  void executeRejectsDuplicateNameWithoutSideEffects() {
    given(demoRepository.existsByName(DemoName.from("duplicate"))).willReturn(true);

    assertThatThrownBy(
            () -> objectUnderTest.execute(new CreateDemoUseCase.Command("duplicate", "desc")))
        .isInstanceOf(DemoAlreadyExistsException.class);

    verify(demoRepository, never()).insert(any());
    verify(domainEventPublisher, never()).publishDemoCreatedEvent(any());
  }

  @Test
  void executeRejectsBlankNameBeforeTouchingTheRepository() {
    assertThatThrownBy(
            () -> objectUnderTest.execute(new CreateDemoUseCase.Command(" ", "description")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(demoRepository, never()).existsByName(any());
  }

  @Test
  void executeRejectsNullCommand() {
    assertThatThrownBy(() -> objectUnderTest.execute(null))
        .isInstanceOf(NullPointerException.class);

    verify(demoRepository, never()).insert(any());
  }

  @Test
  void executeAllowsNullDescription() {
    given(referenceGenerator.generateForDemo()).willReturn("NULLDESC");
    given(demoRepository.existsByName(DemoName.from("no-desc"))).willReturn(false);

    DemoView result = objectUnderTest.execute(new CreateDemoUseCase.Command("no-desc", null));

    assertThat(result.getName()).isEqualTo("no-desc");
    assertThat(result.getReference()).isEqualTo("DEMO-NULLDESC");
    assertThat(result.getDescription()).isNull();
    verify(demoRepository).insert(any());
    verify(domainEventPublisher).publishDemoCreatedEvent(any());
  }
}
