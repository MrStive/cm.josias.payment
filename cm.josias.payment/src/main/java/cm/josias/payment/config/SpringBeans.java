package cm.josias.payment.config;

import cm.josias.payment.adapter.outbound.UuidReferenceGenerator;
import cm.josias.payment.adapter.outbound.messaging.DomainEventOutboxStore;
import cm.josias.payment.adapter.outbound.messaging.JdbcDomainEventOutbox;
import cm.josias.payment.adapter.outbound.messaging.OutboxDomainEventPublisher;
import cm.josias.payment.adapter.outbound.provider.DefaultPaymentProviderGatewayRegistry;
import cm.josias.payment.adapter.outbound.provider.EnvironmentProviderSecretResolver;
import cm.josias.payment.adapter.outbound.provider.flutterwave.FlutterwaveProviderAdapter;
import cm.josias.payment.adapter.outbound.provider.simulated.SimulatedProviderGateway;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcIdempotencyStore;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentAuditRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentStatusHistoryRepository;
import cm.josias.payment.adapter.security.JwtClientApplicationContext;
import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.usecase.CancelPaymentRequestFromEventUseCase;
import cm.josias.payment.application.usecase.CancelPaymentRequestUseCase;
import cm.josias.payment.application.usecase.ChangePaymentProviderActivationUseCase;
import cm.josias.payment.application.usecase.CreatePaymentRequestUseCase;
import cm.josias.payment.application.usecase.ExpireOverduePaymentRequestsUseCase;
import cm.josias.payment.application.usecase.GetApplicationAuditLogByIdUseCase;
import cm.josias.payment.application.usecase.GetPaymentProviderByIdUseCase;
import cm.josias.payment.application.usecase.GetPaymentRequestByIdUseCase;
import cm.josias.payment.application.usecase.ListAdminAuditLogsUseCase;
import cm.josias.payment.application.usecase.ListApplicationAuditLogsUseCase;
import cm.josias.payment.application.usecase.ListAvailablePaymentMethodsUseCase;
import cm.josias.payment.application.usecase.ListPaymentProvidersUseCase;
import cm.josias.payment.application.usecase.ListPaymentRequestStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListPaymentRequestsUseCase;
import cm.josias.payment.application.usecase.RegisterPaymentProviderUseCase;
import cm.josias.payment.application.usecase.UpdatePaymentProviderUseCase;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.SupportedCurrencies;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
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
  public CircuitBreakerRegistry providerCircuitBreakerRegistry(PaymentProperties properties) {
    PaymentProperties.Providers cfg = properties.getProviders();
    CircuitBreakerConfig config =
        CircuitBreakerConfig.custom()
            .failureRateThreshold(cfg.getCircuitBreakerFailureRateThreshold())
            .minimumNumberOfCalls(cfg.getCircuitBreakerMinimumNumberOfCalls())
            .waitDurationInOpenState(
                Duration.ofSeconds(cfg.getCircuitBreakerWaitDurationInOpenStateSeconds()))
            .recordException(
                ex ->
                    !(ex instanceof RestClientResponseException httpEx)
                        || httpEx.getStatusCode().is5xxServerError())
            .build();
    return CircuitBreakerRegistry.of(config);
  }

  @Bean
  public RetryRegistry providerReadRetryRegistry(PaymentProperties properties) {
    PaymentProperties.Providers cfg = properties.getProviders();
    RetryConfig config =
        RetryConfig.custom()
            .maxAttempts(cfg.getReadRetryMaxAttempts())
            .waitDuration(Duration.ofMillis(cfg.getReadRetryWaitDurationMs()))
            .retryOnException(
                ex ->
                    ex instanceof ResourceAccessException
                        || (ex instanceof RestClientResponseException httpEx
                            && httpEx.getStatusCode().is5xxServerError()))
            .build();
    return RetryRegistry.of(config);
  }

  @Bean
  public ProviderSecretResolver providerSecretResolver(PaymentProperties properties) {
    return new EnvironmentProviderSecretResolver(properties.getProviders().getSecrets());
  }

  @Bean
  public FlutterwaveProviderAdapter flutterwaveProviderAdapter(
      ObjectMapper objectMapper,
      ProviderSecretResolver secretResolver,
      CircuitBreakerRegistry circuitBreakerRegistry,
      RetryRegistry retryRegistry,
      PaymentProperties properties) {
    PaymentProperties.Providers cfg = properties.getProviders();
    return new FlutterwaveProviderAdapter(
        objectMapper,
        secretResolver,
        circuitBreakerRegistry.circuitBreaker(FlutterwaveProviderAdapter.PROVIDER_CODE),
        retryRegistry.retry(FlutterwaveProviderAdapter.PROVIDER_CODE + "-READ"),
        cfg.getConnectTimeoutMs(),
        cfg.getReadTimeoutMs());
  }

  @Bean
  public SimulatedProviderGateway simulatedProviderGateway() {
    return new SimulatedProviderGateway();
  }

  @Bean
  public PaymentProviderGatewayRegistry paymentProviderGatewayRegistry(
      List<PaymentProviderGateway> gateways, CircuitBreakerRegistry circuitBreakerRegistry) {
    return new DefaultPaymentProviderGatewayRegistry(gateways, circuitBreakerRegistry);
  }

  @Bean
  public CreatePaymentRequestUseCase createPaymentRequestUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      SupportedCurrencies supportedCurrencies,
      ClientApplicationContext clientApplicationContext,
      IdempotentOperationExecutor idempotentExecutor,
      PaymentProperties properties,
      Clock clock,
      ObjectMapper objectMapper) {
    return new CreatePaymentRequestUseCase(
        paymentRequestRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        supportedCurrencies,
        clientApplicationContext,
        idempotentExecutor,
        Duration.ofHours(properties.getRequests().getDefaultExpirationHours()),
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentRequestView.class));
  }

  @Bean
  public GetPaymentRequestByIdUseCase getPaymentRequestByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository) {
    return new GetPaymentRequestByIdUseCase(clientApplicationContext, paymentRequestRepository);
  }

  @Bean
  public ListPaymentRequestsUseCase listPaymentRequestsUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository) {
    return new ListPaymentRequestsUseCase(clientApplicationContext, paymentRequestRepository);
  }

  @Bean
  public ListPaymentRequestStatusHistoryUseCase listPaymentRequestStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    return new ListPaymentRequestStatusHistoryUseCase(
        clientApplicationContext, paymentRequestRepository, statusHistoryRepository);
  }

  @Bean
  public CancelPaymentRequestUseCase cancelPaymentRequestUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      ClientApplicationContext clientApplicationContext,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new CancelPaymentRequestUseCase(
        paymentRequestRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        clientApplicationContext,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentRequestView.class));
  }

  @Bean
  public CancelPaymentRequestFromEventUseCase cancelPaymentRequestFromEventUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      Clock clock) {
    return new CancelPaymentRequestFromEventUseCase(
        paymentRequestRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        clock);
  }

  @Bean
  public ExpireOverduePaymentRequestsUseCase expireOverduePaymentRequestsUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      PaymentProperties properties,
      Clock clock) {
    return new ExpireOverduePaymentRequestsUseCase(
        paymentRequestRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        properties.getRequests().getExpirationBatchSize(),
        clock);
  }

  @Bean
  public RegisterPaymentProviderUseCase registerPaymentProviderUseCase(
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      SupportedCurrencies supportedCurrencies,
      PaymentAuditLogger auditLogger,
      ClientApplicationContext clientApplicationContext,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new RegisterPaymentProviderUseCase(
        providerRepository,
        gatewayRegistry,
        supportedCurrencies,
        auditLogger,
        clientApplicationContext,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentProviderView.class));
  }

  @Bean
  public UpdatePaymentProviderUseCase updatePaymentProviderUseCase(
      PaymentProviderRepository providerRepository,
      SupportedCurrencies supportedCurrencies,
      PaymentAuditLogger auditLogger,
      ClientApplicationContext clientApplicationContext,
      Clock clock) {
    return new UpdatePaymentProviderUseCase(
        providerRepository, supportedCurrencies, auditLogger, clientApplicationContext, clock);
  }

  @Bean
  public ChangePaymentProviderActivationUseCase changePaymentProviderActivationUseCase(
      PaymentProviderRepository providerRepository,
      PaymentAuditLogger auditLogger,
      ClientApplicationContext clientApplicationContext,
      Clock clock) {
    return new ChangePaymentProviderActivationUseCase(
        providerRepository, auditLogger, clientApplicationContext, clock);
  }

  @Bean
  public GetPaymentProviderByIdUseCase getPaymentProviderByIdUseCase(
      PaymentProviderRepository providerRepository) {
    return new GetPaymentProviderByIdUseCase(providerRepository);
  }

  @Bean
  public ListPaymentProvidersUseCase listPaymentProvidersUseCase(
      PaymentProviderRepository providerRepository) {
    return new ListPaymentProvidersUseCase(providerRepository);
  }

  @Bean
  public ListAvailablePaymentMethodsUseCase listAvailablePaymentMethodsUseCase(
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      ProviderSecretResolver secretResolver,
      SupportedCurrencies supportedCurrencies,
      PaymentProperties properties) {
    return new ListAvailablePaymentMethodsUseCase(
        providerRepository,
        gatewayRegistry,
        secretResolver,
        supportedCurrencies,
        properties.getProviders().getActiveEnvironment());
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
}
