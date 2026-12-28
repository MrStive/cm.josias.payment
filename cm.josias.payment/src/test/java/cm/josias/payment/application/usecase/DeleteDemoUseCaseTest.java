package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.domain.demo.DemoDeletedEvent;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class DeleteDemoUseCaseTest {

  private static final UUID DEMO_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
  private final DemoRepository demoRepository = mock(DemoRepository.class);
  private final DomainEventPublisher domainEventPublisher = mock(DomainEventPublisher.class);
  private DeleteDemoUseCase objectUnderTest;

  @BeforeEach
  void setUp() {
    objectUnderTest = new DeleteDemoUseCase(demoRepository, domainEventPublisher);
  }

  @Test
  void executeDeletesAndPublishesDeletedEvent() {
    given(demoRepository.existsById(DemoId.from(DEMO_ID))).willReturn(true);

    objectUnderTest.execute(new DeleteDemoUseCase.Command(DEMO_ID));

    verify(demoRepository).delete(DemoId.from(DEMO_ID));
    ArgumentCaptor<DemoDeletedEvent> captor = ArgumentCaptor.forClass(DemoDeletedEvent.class);
    verify(domainEventPublisher).publishDemoDeletedEvent(captor.capture());
    org.assertj.core.api.Assertions.assertThat(captor.getValue().id())
        .isEqualTo(DemoId.from(DEMO_ID));
  }

  @Test
  void executeThrowsNotFoundWithoutSideEffects() {
    given(demoRepository.existsById(DemoId.from(DEMO_ID))).willReturn(false);

    assertThatThrownBy(() -> objectUnderTest.execute(new DeleteDemoUseCase.Command(DEMO_ID)))
        .isInstanceOf(DemoNotFoundException.class);

    verify(demoRepository, never()).delete(any());
    verify(domainEventPublisher, never()).publishDemoDeletedEvent(any());
  }

  @Test
  void executeRejectsNullCommand() {
    assertThatThrownBy(() -> objectUnderTest.execute(null))
        .isInstanceOf(NullPointerException.class);

    verify(demoRepository, never()).delete(any());
  }
}
