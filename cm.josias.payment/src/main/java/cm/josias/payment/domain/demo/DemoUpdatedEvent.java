package cm.josias.payment.domain.demo;

public record DemoUpdatedEvent(
    DemoId id, DemoName name, DemoReference reference, DemoDescription description) {}
