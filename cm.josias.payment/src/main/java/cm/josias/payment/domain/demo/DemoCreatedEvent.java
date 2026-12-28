package cm.josias.payment.domain.demo;

public record DemoCreatedEvent(
    DemoId id, DemoName name, DemoReference reference, DemoDescription description) {}
