package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoAlreadyExistsException;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoUpdatedEvent;
import java.util.Objects;
import java.util.UUID;

@TransactionalUseCase
public class UpdateDemoUseCase {

  private final DemoRepository demoRepository;
  private final DomainEventPublisher domainEventPublisher;

  public UpdateDemoUseCase(
      DemoRepository demoRepository, DomainEventPublisher domainEventPublisher) {
    this.demoRepository = demoRepository;
    this.domainEventPublisher = domainEventPublisher;
  }

  public DemoView execute(Command input) {
    Objects.requireNonNull(input, "command must not be null");
    DemoId demoId = DemoId.from(input.demoId());
    Demo demo = demoRepository.load(demoId);
    if (!demo.getName().value().equals(input.name())
        && demoRepository.existsByNameAndIdNot(DemoName.from(input.name()), demoId)) {
      throw new DemoAlreadyExistsException();
    }
    DemoUpdatedEvent event =
        demo.update(DemoName.from(input.name()), DemoDescription.from(input.description()));
    demoRepository.update(demo);
    domainEventPublisher.publishDemoUpdatedEvent(event);
    return DemoView.of(
        demo.getId().value(),
        demo.getName().value(),
        demo.getReference().value(),
        demo.getDescription().value());
  }

  public record Command(UUID demoId, String name, String description) {}
}
