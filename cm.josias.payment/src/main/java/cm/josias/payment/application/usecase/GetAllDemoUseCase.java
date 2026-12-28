package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.Objects;

public class GetAllDemoUseCase {

  private final DemoRepository demoRepository;

  public GetAllDemoUseCase(DemoRepository demoRepository) {
    this.demoRepository = demoRepository;
  }

  public List<DemoView> execute(Query input) {
    Objects.requireNonNull(input, "query must not be null");
    return demoRepository.loadAllAsView(PageSpec.of(input.page(), input.size()));
  }

  public record Query(Integer page, Integer size) {
    public Query() {
      this(null, null);
    }
  }
}
