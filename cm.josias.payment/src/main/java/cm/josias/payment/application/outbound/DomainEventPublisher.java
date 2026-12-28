package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.demo.DemoCreatedEvent;
import cm.josias.payment.domain.demo.DemoDeletedEvent;
import cm.josias.payment.domain.demo.DemoUpdatedEvent;

public interface DomainEventPublisher {

  void publishDemoCreatedEvent(DemoCreatedEvent event);

  void publishDemoUpdatedEvent(DemoUpdatedEvent event);

  void publishDemoDeletedEvent(DemoDeletedEvent event);
}
