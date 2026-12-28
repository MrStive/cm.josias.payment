package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.domain.demo.DemoId;
import java.util.Objects;
import java.util.UUID;

public class GetDemoByIdUseCase {

  private final DemoRepository demoRepository;

  public GetDemoByIdUseCase(DemoRepository demoRepository) {
    this.demoRepository = demoRepository;
  }

  public DemoView execute(Query input) {
    Objects.requireNonNull(input, "query must not be null");
    var demoId = Objects.requireNonNull(input.demoId(), "demoId must not be null");
    return demoRepository.loadAsView(DemoId.from(demoId));
  }

  public record Query(UUID demoId) {}
}
