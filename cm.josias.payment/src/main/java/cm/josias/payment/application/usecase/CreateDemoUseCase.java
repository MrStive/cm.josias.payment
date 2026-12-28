package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoAlreadyExistsException;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoReference;
import java.util.Objects;

@TransactionalUseCase
public class CreateDemoUseCase {

  private final ReferenceGenerator referenceGenerator;
  private final DemoRepository demoRepository;
  private final DomainEventPublisher domainEventPublisher;

  public CreateDemoUseCase(
      ReferenceGenerator referenceGenerator,
      DemoRepository demoRepository,
      DomainEventPublisher domainEventPublisher) {
    this.referenceGenerator = referenceGenerator;
    this.demoRepository = demoRepository;
    this.domainEventPublisher = domainEventPublisher;
  }

  public DemoView execute(Command input) {
    Objects.requireNonNull(input, "command must not be null");
    var name = DemoName.from(input.name());
    if (demoRepository.existsByName(name)) {
      throw new DemoAlreadyExistsException();
    }
    var reference = DemoReference.fromIndex(referenceGenerator.generateForDemo());
    var demo =
        Demo.of(DemoId.generate(), name, reference, DemoDescription.from(input.description()));
    demoRepository.insert(demo);
    domainEventPublisher.publishDemoCreatedEvent(demo.toCreatedEvent());
    return DemoView.of(
        demo.getId().value(),
        demo.getName().value(),
        demo.getReference().value(),
        demo.getDescription().value());
  }

  public record Command(String name, String description) {}
}
