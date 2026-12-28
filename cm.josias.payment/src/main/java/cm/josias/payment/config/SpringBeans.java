package cm.josias.payment.config;

import cm.josias.payment.adapter.outbound.UuidReferenceGenerator;
import cm.josias.payment.adapter.outbound.messaging.DomainEventOutboxStore;
import cm.josias.payment.adapter.outbound.messaging.JdbcDomainEventOutbox;
import cm.josias.payment.adapter.outbound.messaging.OutboxDomainEventPublisher;
import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.DeleteDemoUseCase;
import cm.josias.payment.application.usecase.GetAllDemoUseCase;
import cm.josias.payment.application.usecase.GetDemoByIdUseCase;
import cm.josias.payment.application.usecase.SyncDemoUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(PaymentProperties.class)
public class SpringBeans {

  @Bean
  public DomainEventOutbox domainEventOutbox(JdbcTemplate jdbcTemplate) {
    return new JdbcDomainEventOutbox(jdbcTemplate);
  }

  @Bean
  public DomainEventOutboxStore domainEventOutboxStore(JdbcTemplate jdbcTemplate) {
    return new DomainEventOutboxStore(jdbcTemplate);
  }

  @Bean
  public DomainEventPublisher domainEventPublisher(
      DomainEventOutbox outbox, ObjectMapper objectMapper) {
    return new OutboxDomainEventPublisher(outbox, objectMapper);
  }

  @Bean
  public ReferenceGenerator referenceGenerator() {
    return new UuidReferenceGenerator();
  }

  @Bean
  public CreateDemoUseCase createDemoUseCase(
      DemoRepository demoRepository,
      DomainEventPublisher domainEventPublisher,
      ReferenceGenerator referenceGenerator) {
    return new CreateDemoUseCase(referenceGenerator, demoRepository, domainEventPublisher);
  }

  @Bean
  public GetAllDemoUseCase getAllDemoUseCase(DemoRepository demoRepository) {
    return new GetAllDemoUseCase(demoRepository);
  }

  @Bean
  public GetDemoByIdUseCase getDemoByIdUseCase(DemoRepository demoRepository) {
    return new GetDemoByIdUseCase(demoRepository);
  }

  @Bean
  public UpdateDemoUseCase updateDemoUseCase(
      DemoRepository demoRepository, DomainEventPublisher domainEventPublisher) {
    return new UpdateDemoUseCase(demoRepository, domainEventPublisher);
  }

  @Bean
  public DeleteDemoUseCase deleteDemoUseCase(
      DemoRepository demoRepository, DomainEventPublisher domainEventPublisher) {
    return new DeleteDemoUseCase(demoRepository, domainEventPublisher);
  }

  @Bean
  public SyncDemoUseCase syncDemoUseCase(
      DemoRepository demoRepository, ReferenceGenerator referenceGenerator) {
    return new SyncDemoUseCase(demoRepository, referenceGenerator);
  }
}
