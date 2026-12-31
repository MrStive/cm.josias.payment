package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.RefundRepository;
import com.domeni.kapita.jpa.autoconfigure.EnableKapitaJpaRepositories;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@EntityScan(basePackages = {"cm.josias.payment.adapter.persistence.jpa"})
@EnableKapitaJpaRepositories(basePackages = {"cm.josias.payment.adapter.persistence.jpa"})
@Configuration
public class PaymentJpaConfiguration {

  @Bean
  PaymentProviderRepository paymentProviderRepository(
      PaymentProviderSpringRepository springRepository) {
    return new JpaPaymentProviderRepository(springRepository);
  }

  @Bean
  PaymentRequestRepository paymentRequestRepository(
      PaymentRequestSpringRepository springRepository, JpaMapper jpaMapper) {
    return new JpaPaymentRequestRepository(springRepository, jpaMapper);
  }

  @Bean
  PaymentTransactionRepository paymentTransactionRepository(
      PaymentTransactionSpringRepository springRepository, JpaMapper jpaMapper) {
    return new JpaPaymentTransactionRepository(springRepository, jpaMapper);
  }

  @Bean
  ManualPaymentRepository manualPaymentRepository(
      ManualPaymentSpringRepository springRepository, JpaMapper jpaMapper) {
    return new JpaManualPaymentRepository(springRepository, jpaMapper);
  }

  @Bean
  RefundRepository refundRepository(RefundSpringRepository springRepository, JpaMapper jpaMapper) {
    return new JpaRefundRepository(springRepository, jpaMapper);
  }
}
