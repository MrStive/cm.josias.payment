package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReadDemoUseCasesTest {

  private static final UUID DEMO_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
  private final DemoRepository demoRepository = mock(DemoRepository.class);

  @Test
  void getByIdDelegatesToViewRepository() {
    DemoView view = DemoView.of(DEMO_ID, "name", "DEMO-ABC12345", "description");
    given(demoRepository.loadAsView(DemoId.from(DEMO_ID))).willReturn(view);

    DemoView result =
        new GetDemoByIdUseCase(demoRepository).execute(new GetDemoByIdUseCase.Query(DEMO_ID));

    assertThat(result).isSameAs(view);
    verify(demoRepository).loadAsView(DemoId.from(DEMO_ID));
  }

  @Test
  void getByIdPropagatesNotFoundAndRejectsNullInputs() {
    var useCase = new GetDemoByIdUseCase(demoRepository);
    given(demoRepository.loadAsView(DemoId.from(DEMO_ID))).willThrow(new DemoNotFoundException());

    assertThatThrownBy(() -> useCase.execute(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> useCase.execute(new GetDemoByIdUseCase.Query(null)))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> useCase.execute(new GetDemoByIdUseCase.Query(DEMO_ID)))
        .isInstanceOf(DemoNotFoundException.class);
  }

  @Test
  void getAllUsesBoundedDefaultPageAndRejectsNullQuery() {
    List<DemoView> views = List.of(DemoView.of(DEMO_ID, "name", "DEMO-ABC12345", "description"));
    given(demoRepository.loadAllAsView(new PageSpec(0, 50))).willReturn(views);
    var useCase = new GetAllDemoUseCase(demoRepository);

    assertThat(useCase.execute(new GetAllDemoUseCase.Query())).isEqualTo(views);
    assertThat(useCase.execute(new GetAllDemoUseCase.Query(null, null))).isEqualTo(views);
    assertThatThrownBy(() -> useCase.execute(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void getAllAcceptsPageSpecBoundsAndRejectsInvalidPagination() {
    var useCase = new GetAllDemoUseCase(demoRepository);
    given(demoRepository.loadAllAsView(new PageSpec(0, 1))).willReturn(List.of());
    given(demoRepository.loadAllAsView(new PageSpec(0, PageSpec.MAX_SIZE))).willReturn(List.of());

    assertThat(useCase.execute(new GetAllDemoUseCase.Query(0, 1))).isEmpty();
    assertThat(useCase.execute(new GetAllDemoUseCase.Query(0, PageSpec.MAX_SIZE))).isEmpty();
    assertThatThrownBy(() -> useCase.execute(new GetAllDemoUseCase.Query(-1, 10)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> useCase.execute(new GetAllDemoUseCase.Query(0, 0)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> useCase.execute(new GetAllDemoUseCase.Query(0, PageSpec.MAX_SIZE + 1)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
