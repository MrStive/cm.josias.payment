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
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoAlreadyExistsException;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import cm.josias.payment.domain.demo.DemoReference;
import cm.josias.payment.domain.demo.DemoUpdatedEvent;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class UpdateDemoUseCaseTest {

  private static final UUID DEMO_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

  private final DemoRepository demoRepository = mock(DemoRepository.class);
  private final DomainEventPublisher domainEventPublisher = mock(DomainEventPublisher.class);
  private UpdateDemoUseCase objectUnderTest;

  @BeforeEach
  void setUp() {
    objectUnderTest = new UpdateDemoUseCase(demoRepository, domainEventPublisher);
  }

  @Test
  void executeUpdatesMutableFieldsAndPublishesUpdatedEvent() {
    Demo existing =
        Demo.of(
            DemoId.from(DEMO_ID),
            DemoName.from("old"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("old description"));
    given(demoRepository.load(DemoId.from(DEMO_ID))).willReturn(existing);
    given(demoRepository.existsByNameAndIdNot(DemoName.from("new"), DemoId.from(DEMO_ID)))
        .willReturn(false);
    given(demoRepository.update(any())).willAnswer(invocation -> invocation.getArgument(0));

    DemoView result =
        objectUnderTest.execute(new UpdateDemoUseCase.Command(DEMO_ID, "new", "new description"));

    verify(demoRepository).update(existing);
    ArgumentCaptor<DemoUpdatedEvent> eventCaptor = ArgumentCaptor.forClass(DemoUpdatedEvent.class);
    verify(domainEventPublisher).publishDemoUpdatedEvent(eventCaptor.capture());
    DemoUpdatedEvent event = eventCaptor.getValue();
    assertThat(event.id()).isEqualTo(DemoId.from(DEMO_ID));
    assertThat(event.name().value()).isEqualTo("new");
    assertThat(event.description().value()).isEqualTo("new description");
    assertThat(event.reference().value()).isEqualTo("DEMO-ABC12345");

    assertThat(result.getDemoId()).isEqualTo(DEMO_ID);
    assertThat(result.getName()).isEqualTo("new");
    assertThat(result.getReference()).isEqualTo("DEMO-ABC12345");
    assertThat(result.getDescription()).isEqualTo("new description");
  }

  @Test
  void executeAllowsKeepingTheSameNameWithoutConflictLookup() {
    Demo existing =
        Demo.of(
            DemoId.from(DEMO_ID),
            DemoName.from("same"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("old"));
    given(demoRepository.load(DemoId.from(DEMO_ID))).willReturn(existing);
    given(demoRepository.update(any())).willAnswer(invocation -> invocation.getArgument(0));

    objectUnderTest.execute(new UpdateDemoUseCase.Command(DEMO_ID, "same", "new description"));

    verify(demoRepository, never()).existsByNameAndIdNot(any(), any());
    verify(demoRepository).update(existing);
  }

  @Test
  void executeRejectsNameOwnedByAnotherDemo() {
    Demo existing =
        Demo.of(
            DemoId.from(DEMO_ID),
            DemoName.from("old"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("old"));
    given(demoRepository.load(DemoId.from(DEMO_ID))).willReturn(existing);
    given(demoRepository.existsByNameAndIdNot(DemoName.from("taken"), DemoId.from(DEMO_ID)))
        .willReturn(true);

    assertThatThrownBy(
            () ->
                objectUnderTest.execute(
                    new UpdateDemoUseCase.Command(DEMO_ID, "taken", "description")))
        .isInstanceOf(DemoAlreadyExistsException.class);

    verify(demoRepository, never()).update(any());
    verify(domainEventPublisher, never()).publishDemoUpdatedEvent(any());
  }

  @Test
  void executePropagatesNotFound() {
    given(demoRepository.load(DemoId.from(DEMO_ID))).willThrow(new DemoNotFoundException());

    assertThatThrownBy(
            () ->
                objectUnderTest.execute(
                    new UpdateDemoUseCase.Command(DEMO_ID, "new", "description")))
        .isInstanceOf(DemoNotFoundException.class);
  }

  @Test
  void executeRejectsNullCommand() {
    assertThatThrownBy(() -> objectUnderTest.execute(null))
        .isInstanceOf(NullPointerException.class);

    verify(demoRepository, never()).load(any());
  }

  @Test
  void executeRejectsBlankNameWithoutUpdatingOrPublishing() {
    Demo existing =
        Demo.of(
            DemoId.from(DEMO_ID),
            DemoName.from("old"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("old"));
    given(demoRepository.load(DemoId.from(DEMO_ID))).willReturn(existing);

    assertThatThrownBy(
            () ->
                objectUnderTest.execute(new UpdateDemoUseCase.Command(DEMO_ID, "   ", "new desc")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(demoRepository, never()).update(any());
    verify(domainEventPublisher, never()).publishDemoUpdatedEvent(any());
  }
}
