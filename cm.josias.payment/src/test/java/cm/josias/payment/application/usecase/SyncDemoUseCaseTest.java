package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoReference;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SyncDemoUseCaseTest {

  private static final UUID DEMO_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
  private final DemoRepository demoRepository = mock(DemoRepository.class);
  private final ReferenceGenerator referenceGenerator = mock(ReferenceGenerator.class);
  private SyncDemoUseCase objectUnderTest;

  @BeforeEach
  void setUp() {
    objectUnderTest = new SyncDemoUseCase(demoRepository, referenceGenerator);
  }

  @Test
  void executeUpdatesExistingProjectionWithoutTouchingReference() {
    Demo existing =
        Demo.of(
            DemoId.from(DEMO_ID),
            DemoName.from("old"),
            DemoReference.from("DEMO-ORIGINAL"),
            DemoDescription.from("old description"));
    given(demoRepository.existsById(DemoId.from(DEMO_ID))).willReturn(true);
    given(demoRepository.load(DemoId.from(DEMO_ID))).willReturn(existing);
    given(demoRepository.update(any())).willAnswer(invocation -> invocation.getArgument(0));

    objectUnderTest.execute(new SyncDemoUseCase.Command(DEMO_ID, "synced", "synced description"));

    verify(demoRepository).update(existing);
    verify(demoRepository, never()).insert(any());
    verify(referenceGenerator, never()).generateForDemo();
    assertThat(existing.getName().value()).isEqualTo("synced");
    assertThat(existing.getDescription().value()).isEqualTo("synced description");
    assertThat(existing.getReference().value()).isEqualTo("DEMO-ORIGINAL");
  }

  @Test
  void executeCreatesProjectionWithGeneratedReferenceForUnknownDemo() {
    given(demoRepository.existsById(DemoId.from(DEMO_ID))).willReturn(false);
    given(referenceGenerator.generateForDemo()).willReturn("GEN12345");

    objectUnderTest.execute(new SyncDemoUseCase.Command(DEMO_ID, "new", "new description"));

    ArgumentCaptor<Demo> captor = ArgumentCaptor.forClass(Demo.class);
    verify(demoRepository).insert(captor.capture());
    Demo inserted = captor.getValue();
    assertThat(inserted.getId()).isEqualTo(DemoId.from(DEMO_ID));
    assertThat(inserted.getName().value()).isEqualTo("new");
    assertThat(inserted.getReference().value()).isEqualTo("DEMO-GEN12345");
    assertThat(inserted.getDescription().value()).isEqualTo("new description");
    verify(demoRepository, never()).update(any());
  }

  @Test
  void executeAllowsNullDescriptionOnCreate() {
    given(demoRepository.existsById(DemoId.from(DEMO_ID))).willReturn(false);
    given(referenceGenerator.generateForDemo()).willReturn("GENNULL1");

    objectUnderTest.execute(new SyncDemoUseCase.Command(DEMO_ID, "new-no-desc", null));

    ArgumentCaptor<Demo> captor = ArgumentCaptor.forClass(Demo.class);
    verify(demoRepository).insert(captor.capture());
    assertThat(captor.getValue().getDescription().value()).isNull();
  }

  @Test
  void executeRejectsInvalidCommandInputs() {
    assertThatThrownBy(() -> objectUnderTest.execute(null))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> objectUnderTest.execute(new SyncDemoUseCase.Command(null, "n", "d")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () -> objectUnderTest.execute(new SyncDemoUseCase.Command(DEMO_ID, "   ", "d")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(demoRepository, never()).insert(any());
    verify(demoRepository, never()).update(any());
  }
}
