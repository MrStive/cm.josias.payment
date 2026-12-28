package cm.josias.payment.config;

import cm.josias.payment.adapter.outbound.UuidReferenceGenerator;
import cm.josias.payment.adapter.outbound.messaging.DomainEventOutboxStore;
import cm.josias.payment.adapter.outbound.messaging.JdbcDomainEventOutbox;
import cm.josias.payment.adapter.outbound.messaging.OutboxDomainEventPublisher;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcIdempotencyStore;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentAuditRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentStatusHistoryRepository;
import cm.josias.payment.adapter.security.JwtClientApplicationContext;
import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.DeleteDemoUseCase;
import cm.josias.payment.application.usecase.GetAllDemoUseCase;
import cm.josias.payment.application.usecase.GetApplicationAuditLogByIdUseCase;
import cm.josias.payment.application.usecase.GetDemoByIdUseCase;
import cm.josias.payment.application.usecase.ListAdminAuditLogsUseCase;
import cm.josias.payment.application.usecase.ListApplicationAuditLogsUseCase;
import cm.josias.payment.application.usecase.SyncDemoUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.domain.common.SupportedCurrencies;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(PaymentProperties.class)
public class SpringBeans {

  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  public SupportedCurrencies supportedCurrencies(PaymentProperties properties) {
    return SupportedCurrencies.fromCodes(properties.getSupportedCurrencies());
  }

  @Bean
  public ClientApplicationContext clientApplicationContext(PaymentProperties properties) {
    return new JwtClientApplicationContext(properties.getSecurity().getApplicationIdClaims());
  }

  @Bean
  public IdempotencyStore idempotencyStore(JdbcTemplate jdbcTemplate) {
    return new JdbcIdempotencyStore(jdbcTemplate);
  }

  @Bean
  public IdempotentOperationExecutor idempotentOperationExecutor(
      IdempotencyStore idempotencyStore, Clock clock, PaymentProperties properties) {
    return new IdempotentOperationExecutor(
        idempotencyStore, clock, Duration.ofHours(properties.getIdempotency().getTtlHours()));
  }

  @Bean
  public JdbcPaymentAuditRepository jdbcPaymentAuditRepository(JdbcTemplate jdbcTemplate) {
    return new JdbcPaymentAuditRepository(jdbcTemplate);
  }

  @Bean
  public PaymentStatusHistoryRepository paymentStatusHistoryRepository(JdbcTemplate jdbcTemplate) {
    return new JdbcPaymentStatusHistoryRepository(jdbcTemplate);
  }

  @Bean
  public ListApplicationAuditLogsUseCase listApplicationAuditLogsUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentAuditQueryRepository paymentAuditQueryRepository) {
    return new ListApplicationAuditLogsUseCase(
        clientApplicationContext, paymentAuditQueryRepository);
  }

  @Bean
  public GetApplicationAuditLogByIdUseCase getApplicationAuditLogByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentAuditQueryRepository paymentAuditQueryRepository) {
    return new GetApplicationAuditLogByIdUseCase(
        clientApplicationContext, paymentAuditQueryRepository);
  }

  @Bean
  public ListAdminAuditLogsUseCase listAdminAuditLogsUseCase(
      PaymentAuditQueryRepository paymentAuditQueryRepository) {
    return new ListAdminAuditLogsUseCase(paymentAuditQueryRepository);
  }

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
