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
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcManualPaymentCorrectionRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentAuditRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentEvidenceRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentNotificationRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcPaymentStatusHistoryRepository;
import cm.josias.payment.adapter.persistence.jdbc.outbound.JdbcReconciliationAnomalyRepository;
import cm.josias.payment.adapter.security.JwtClientApplicationContext;
import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.ManualPaymentCorrectionRepository;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.usecase.AttachManualPaymentEvidenceUseCase;
import cm.josias.payment.application.usecase.CancelManualPaymentUseCase;
import cm.josias.payment.application.usecase.CancelPaymentRequestFromEventUseCase;
import cm.josias.payment.application.usecase.CancelPaymentRequestUseCase;
import cm.josias.payment.application.usecase.CancelTransactionUseCase;
import cm.josias.payment.application.usecase.ChangePaymentProviderActivationUseCase;
import cm.josias.payment.application.usecase.ConfirmRefundUseCase;
import cm.josias.payment.application.usecase.CorrectManualPaymentUseCase;
import cm.josias.payment.application.usecase.CreatePaymentRequestUseCase;
import cm.josias.payment.application.usecase.ExpireOverduePaymentRequestsUseCase;
import cm.josias.payment.application.usecase.FailRefundUseCase;
import cm.josias.payment.application.usecase.GetApplicationAuditLogByIdUseCase;
import cm.josias.payment.application.usecase.GetManualPaymentByIdUseCase;
import cm.josias.payment.application.usecase.GetManualPaymentReceiptUseCase;
import cm.josias.payment.application.usecase.GetPaymentNotificationByIdUseCase;
import cm.josias.payment.application.usecase.GetPaymentProviderByIdUseCase;
import cm.josias.payment.application.usecase.GetPaymentRequestByIdUseCase;
import cm.josias.payment.application.usecase.GetReconciliationAnomalyByIdUseCase;
import cm.josias.payment.application.usecase.GetRefundByIdUseCase;
import cm.josias.payment.application.usecase.GetTransactionByIdUseCase;
import cm.josias.payment.application.usecase.GetTransactionReceiptUseCase;
import cm.josias.payment.application.usecase.InitiateElectronicPaymentUseCase;
import cm.josias.payment.application.usecase.InitiateElectronicRefundUseCase;
import cm.josias.payment.application.usecase.ListAdminAuditLogsUseCase;
import cm.josias.payment.application.usecase.ListApplicationAuditLogsUseCase;
import cm.josias.payment.application.usecase.ListAvailablePaymentMethodsUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentCorrectionsUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentEvidencesUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentsUseCase;
import cm.josias.payment.application.usecase.ListPaymentNotificationsUseCase;
import cm.josias.payment.application.usecase.ListPaymentProvidersUseCase;
import cm.josias.payment.application.usecase.ListPaymentRequestStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListPaymentRequestsUseCase;
import cm.josias.payment.application.usecase.ListReconciliationAnomaliesUseCase;
import cm.josias.payment.application.usecase.ListRefundEvidencesUseCase;
import cm.josias.payment.application.usecase.ListRefundStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListRefundsUseCase;
import cm.josias.payment.application.usecase.ListTransactionStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListTransactionsUseCase;
import cm.josias.payment.application.usecase.ReceiveProviderWebhookUseCase;
import cm.josias.payment.application.usecase.ReconcileProviderTransactionsUseCase;
import cm.josias.payment.application.usecase.RecordManualPaymentUseCase;
import cm.josias.payment.application.usecase.RecordManualRefundUseCase;
import cm.josias.payment.application.usecase.RegisterPaymentProviderUseCase;
import cm.josias.payment.application.usecase.RejectManualPaymentUseCase;
import cm.josias.payment.application.usecase.ReplayPaymentNotificationUseCase;
import cm.josias.payment.application.usecase.ResolveReconciliationAnomalyUseCase;
import cm.josias.payment.application.usecase.UpdatePaymentProviderUseCase;
import cm.josias.payment.application.usecase.ValidateManualPaymentUseCase;
import cm.josias.payment.application.usecase.VerifyPendingTransactionsBatchUseCase;
import cm.josias.payment.application.usecase.VerifyTransactionStatusUseCase;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.application.views.RefundView;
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
import org.springframework.transaction.PlatformTransactionManager;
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
  public PaymentNotificationRepository paymentNotificationRepository(JdbcTemplate jdbcTemplate) {
    return new JdbcPaymentNotificationRepository(jdbcTemplate);
  }

  @Bean
  public ReceiveProviderWebhookUseCase receiveProviderWebhookUseCase(
      PaymentNotificationRepository notificationRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      PaymentProperties properties,
      Clock clock) {
    return new ReceiveProviderWebhookUseCase(
        notificationRepository,
        transactionRepository,
        requestRepository,
        providerRepository,
        gatewayRegistry,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        transactionRunner,
        properties.getProviders().getActiveEnvironment(),
        clock);
  }

  @Bean
  public ReplayPaymentNotificationUseCase replayPaymentNotificationUseCase(
      PaymentNotificationRepository notificationRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      Clock clock) {
    return new ReplayPaymentNotificationUseCase(
        notificationRepository,
        transactionRepository,
        requestRepository,
        providerRepository,
        gatewayRegistry,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        transactionRunner,
        clock);
  }

  @Bean
  public GetPaymentNotificationByIdUseCase getPaymentNotificationByIdUseCase(
      PaymentNotificationRepository notificationRepository) {
    return new GetPaymentNotificationByIdUseCase(notificationRepository);
  }

  @Bean
  public ListPaymentNotificationsUseCase listPaymentNotificationsUseCase(
      PaymentNotificationRepository notificationRepository) {
    return new ListPaymentNotificationsUseCase(notificationRepository);
  }

  @Bean
  public ManualPaymentCorrectionRepository manualPaymentCorrectionRepository(
      JdbcTemplate jdbcTemplate) {
    return new JdbcManualPaymentCorrectionRepository(jdbcTemplate);
  }

  @Bean
  public PaymentEvidenceRepository paymentEvidenceRepository(JdbcTemplate jdbcTemplate) {
    return new JdbcPaymentEvidenceRepository(jdbcTemplate);
  }

  @Bean
  public RecordManualPaymentUseCase recordManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentEvidenceRepository evidenceRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      SupportedCurrencies supportedCurrencies,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new RecordManualPaymentUseCase(
        clientApplicationContext,
        manualPaymentRepository,
        evidenceRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        supportedCurrencies,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, ManualPaymentView.class));
  }

  @Bean
  public ValidateManualPaymentUseCase validateManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new ValidateManualPaymentUseCase(
        clientApplicationContext,
        manualPaymentRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, ManualPaymentView.class));
  }

  @Bean
  public RejectManualPaymentUseCase rejectManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new RejectManualPaymentUseCase(
        clientApplicationContext,
        manualPaymentRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, ManualPaymentView.class));
  }

  @Bean
  public CorrectManualPaymentUseCase correctManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      ManualPaymentCorrectionRepository correctionRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      SupportedCurrencies supportedCurrencies,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new CorrectManualPaymentUseCase(
        clientApplicationContext,
        manualPaymentRepository,
        correctionRepository,
        auditLogger,
        domainEventPublisher,
        supportedCurrencies,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, ManualPaymentView.class));
  }

  @Bean
  public CancelManualPaymentUseCase cancelManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new CancelManualPaymentUseCase(
        clientApplicationContext,
        manualPaymentRepository,
        refundRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, ManualPaymentView.class));
  }

  @Bean
  public AttachManualPaymentEvidenceUseCase attachManualPaymentEvidenceUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentEvidenceRepository evidenceRepository,
      PaymentAuditLogger auditLogger,
      Clock clock) {
    return new AttachManualPaymentEvidenceUseCase(
        clientApplicationContext, manualPaymentRepository, evidenceRepository, auditLogger, clock);
  }

  @Bean
  public GetManualPaymentByIdUseCase getManualPaymentByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository) {
    return new GetManualPaymentByIdUseCase(clientApplicationContext, manualPaymentRepository);
  }

  @Bean
  public ListManualPaymentsUseCase listManualPaymentsUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository) {
    return new ListManualPaymentsUseCase(clientApplicationContext, manualPaymentRepository);
  }

  @Bean
  public ListManualPaymentEvidencesUseCase listManualPaymentEvidencesUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentEvidenceRepository evidenceRepository) {
    return new ListManualPaymentEvidencesUseCase(
        clientApplicationContext, manualPaymentRepository, evidenceRepository);
  }

  @Bean
  public ListManualPaymentCorrectionsUseCase listManualPaymentCorrectionsUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      ManualPaymentCorrectionRepository correctionRepository) {
    return new ListManualPaymentCorrectionsUseCase(
        clientApplicationContext, manualPaymentRepository, correctionRepository);
  }

  @Bean
  public ListManualPaymentStatusHistoryUseCase listManualPaymentStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    return new ListManualPaymentStatusHistoryUseCase(
        clientApplicationContext, manualPaymentRepository, statusHistoryRepository);
  }

  @Bean
  public GetManualPaymentReceiptUseCase getManualPaymentReceiptUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository) {
    return new GetManualPaymentReceiptUseCase(clientApplicationContext, manualPaymentRepository);
  }

  @Bean
  public InitiateElectronicRefundUseCase initiateElectronicRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentProviderRepository providerRepository,
      RefundRepository refundRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotencyStore idempotencyStore,
      ReferenceGenerator referenceGenerator,
      TransactionRunner transactionRunner,
      PaymentProperties properties,
      Clock clock,
      ObjectMapper objectMapper) {
    return new InitiateElectronicRefundUseCase(
        clientApplicationContext,
        transactionRepository,
        providerRepository,
        refundRepository,
        gatewayRegistry,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotencyStore,
        referenceGenerator,
        transactionRunner,
        Duration.ofHours(properties.getIdempotency().getTtlHours()),
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, RefundView.class));
  }

  @Bean
  public RecordManualRefundUseCase recordManualRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      ManualPaymentRepository manualPaymentRepository,
      RefundRepository refundRepository,
      PaymentEvidenceRepository evidenceRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      ReferenceGenerator referenceGenerator,
      PaymentProperties properties,
      Clock clock,
      ObjectMapper objectMapper) {
    return new RecordManualRefundUseCase(
        clientApplicationContext,
        transactionRepository,
        manualPaymentRepository,
        refundRepository,
        evidenceRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        referenceGenerator,
        properties.getRefunds().isManualEvidenceRequired(),
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, RefundView.class));
  }

  @Bean
  public ConfirmRefundUseCase confirmRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new ConfirmRefundUseCase(
        clientApplicationContext,
        refundRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, RefundView.class));
  }

  @Bean
  public FailRefundUseCase failRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new FailRefundUseCase(
        clientApplicationContext,
        refundRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, RefundView.class));
  }

  @Bean
  public GetRefundByIdUseCase getRefundByIdUseCase(
      ClientApplicationContext clientApplicationContext, RefundRepository refundRepository) {
    return new GetRefundByIdUseCase(clientApplicationContext, refundRepository);
  }

  @Bean
  public ListRefundsUseCase listRefundsUseCase(
      ClientApplicationContext clientApplicationContext, RefundRepository refundRepository) {
    return new ListRefundsUseCase(clientApplicationContext, refundRepository);
  }

  @Bean
  public ListRefundStatusHistoryUseCase listRefundStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    return new ListRefundStatusHistoryUseCase(
        clientApplicationContext, refundRepository, statusHistoryRepository);
  }

  @Bean
  public ListRefundEvidencesUseCase listRefundEvidencesUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentEvidenceRepository evidenceRepository) {
    return new ListRefundEvidencesUseCase(
        clientApplicationContext, refundRepository, evidenceRepository);
  }

  @Bean
  public ReconciliationAnomalyRepository reconciliationAnomalyRepository(
      JdbcTemplate jdbcTemplate) {
    return new JdbcReconciliationAnomalyRepository(jdbcTemplate);
  }

  @Bean
  public ReconcileProviderTransactionsUseCase reconcileProviderTransactionsUseCase(
      PaymentProviderRepository providerRepository,
      PaymentTransactionRepository transactionRepository,
      ReconciliationAnomalyRepository anomalyRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentAuditLogger auditLogger,
      TransactionRunner transactionRunner,
      PaymentProperties properties,
      Clock clock) {
    return new ReconcileProviderTransactionsUseCase(
        providerRepository,
        transactionRepository,
        anomalyRepository,
        gatewayRegistry,
        auditLogger,
        transactionRunner,
        properties.getProviders().getActiveEnvironment(),
        clock);
  }

  @Bean
  public VerifyPendingTransactionsBatchUseCase verifyPendingTransactionsBatchUseCase(
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      ReconciliationAnomalyRepository anomalyRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      Clock clock) {
    return new VerifyPendingTransactionsBatchUseCase(
        transactionRepository,
        requestRepository,
        providerRepository,
        anomalyRepository,
        gatewayRegistry,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        transactionRunner,
        clock);
  }

  @Bean
  public ListReconciliationAnomaliesUseCase listReconciliationAnomaliesUseCase(
      ReconciliationAnomalyRepository anomalyRepository) {
    return new ListReconciliationAnomaliesUseCase(anomalyRepository);
  }

  @Bean
  public GetReconciliationAnomalyByIdUseCase getReconciliationAnomalyByIdUseCase(
      ReconciliationAnomalyRepository anomalyRepository) {
    return new GetReconciliationAnomalyByIdUseCase(anomalyRepository);
  }

  @Bean
  public ResolveReconciliationAnomalyUseCase resolveReconciliationAnomalyUseCase(
      ReconciliationAnomalyRepository anomalyRepository,
      PaymentAuditLogger auditLogger,
      Clock clock) {
    return new ResolveReconciliationAnomalyUseCase(anomalyRepository, auditLogger, clock);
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
      PaymentRequestRepository paymentRequestRepository,
      PaymentTransactionRepository paymentTransactionRepository) {
    return new GetPaymentRequestByIdUseCase(
        clientApplicationContext, paymentRequestRepository, paymentTransactionRepository);
  }

  @Bean
  public TransactionRunner transactionRunner(PlatformTransactionManager transactionManager) {
    return new SpringTransactionRunner(transactionManager);
  }

  @Bean
  public InitiateElectronicPaymentUseCase initiateElectronicPaymentUseCase(
      PaymentRequestRepository requestRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      ProviderSecretResolver secretResolver,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      ClientApplicationContext clientApplicationContext,
      IdempotencyStore idempotencyStore,
      ReferenceGenerator referenceGenerator,
      TransactionRunner transactionRunner,
      PaymentProperties properties,
      Clock clock,
      ObjectMapper objectMapper) {
    PaymentProperties.Transactions txCfg = properties.getTransactions();
    return new InitiateElectronicPaymentUseCase(
        requestRepository,
        transactionRepository,
        providerRepository,
        gatewayRegistry,
        secretResolver,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        clientApplicationContext,
        idempotencyStore,
        referenceGenerator,
        transactionRunner,
        properties.getProviders().getActiveEnvironment(),
        Duration.ofHours(properties.getIdempotency().getTtlHours()),
        Duration.ofMinutes(txCfg.getMobileMoneyExpirationMinutes()),
        Duration.ofMinutes(txCfg.getCardExpirationMinutes()),
        Duration.ofMinutes(txCfg.getDefaultExpirationMinutes()),
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentTransactionView.class));
  }

  @Bean
  public VerifyTransactionStatusUseCase verifyTransactionStatusUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      Clock clock) {
    return new VerifyTransactionStatusUseCase(
        clientApplicationContext,
        transactionRepository,
        requestRepository,
        providerRepository,
        gatewayRegistry,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        transactionRunner,
        clock);
  }

  @Bean
  public CancelTransactionUseCase cancelTransactionUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      ObjectMapper objectMapper) {
    return new CancelTransactionUseCase(
        clientApplicationContext,
        transactionRepository,
        requestRepository,
        statusHistoryRepository,
        auditLogger,
        domainEventPublisher,
        idempotentExecutor,
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentTransactionView.class));
  }

  @Bean
  public GetTransactionByIdUseCase getTransactionByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository) {
    return new GetTransactionByIdUseCase(clientApplicationContext, transactionRepository);
  }

  @Bean
  public ListTransactionsUseCase listTransactionsUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository) {
    return new ListTransactionsUseCase(clientApplicationContext, transactionRepository);
  }

  @Bean
  public ListTransactionStatusHistoryUseCase listTransactionStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    return new ListTransactionStatusHistoryUseCase(
        clientApplicationContext, transactionRepository, statusHistoryRepository);
  }

  @Bean
  public GetTransactionReceiptUseCase getTransactionReceiptUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository) {
    return new GetTransactionReceiptUseCase(
        clientApplicationContext, transactionRepository, requestRepository);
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
