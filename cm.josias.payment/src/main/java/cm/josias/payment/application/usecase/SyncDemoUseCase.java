package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoReference;
import java.util.Objects;
import java.util.UUID;

/**
 * Applies an inbound DEMO_SYNC_REQUESTED projection update without publishing an outgoing event.
 */
@TransactionalUseCase
public class SyncDemoUseCase {

  private final DemoRepository demoRepository;
  private final ReferenceGenerator referenceGenerator;

  public SyncDemoUseCase(DemoRepository demoRepository, ReferenceGenerator referenceGenerator) {
    this.demoRepository = demoRepository;
    this.referenceGenerator = referenceGenerator;
  }

  public void execute(Command input) {
    Objects.requireNonNull(input, "command must not be null");
    var demoId = DemoId.from(Objects.requireNonNull(input.demoId(), "demoId must not be null"));
    var name = DemoName.from(input.name());
    var description = DemoDescription.from(input.description());
    if (demoRepository.existsById(demoId)) {
      Demo existing = demoRepository.load(demoId);
      existing.sync(name, description);
      demoRepository.update(existing);
      return;
    }
    var reference = DemoReference.fromIndex(referenceGenerator.generateForDemo());
    demoRepository.insert(Demo.of(demoId, name, reference, description));
  }

  public record Command(UUID demoId, String name, String description) {}
}
