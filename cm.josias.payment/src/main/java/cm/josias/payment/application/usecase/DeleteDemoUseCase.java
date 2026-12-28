package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.domain.demo.DemoDeletedEvent;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import java.util.Objects;
import java.util.UUID;

@TransactionalUseCase
public class DeleteDemoUseCase {

  private final DemoRepository demoRepository;
  private final DomainEventPublisher domainEventPublisher;

  public DeleteDemoUseCase(
      DemoRepository demoRepository, DomainEventPublisher domainEventPublisher) {
    this.demoRepository = demoRepository;
    this.domainEventPublisher = domainEventPublisher;
  }

  public void execute(Command input) {
    Objects.requireNonNull(input, "command must not be null");
    var demoId = DemoId.from(input.demoId());
    if (!demoRepository.existsById(demoId)) {
      throw new DemoNotFoundException();
    }
    demoRepository.delete(demoId);
    domainEventPublisher.publishDemoDeletedEvent(new DemoDeletedEvent(demoId));
  }

  public record Command(UUID demoId) {}
}
