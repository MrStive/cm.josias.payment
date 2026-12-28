package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import com.domeni.kapita.jpa.autoconfigure.EnableKapitaJpaRepositories;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@EntityScan(basePackages = {"cm.josias.payment.adapter.persistence.jpa"})
@EnableKapitaJpaRepositories(basePackages = {"cm.josias.payment.adapter.persistence.jpa"})
@Configuration
public class DemoJpaConfiguration {

  @Bean
  DemoRepository demoRepository(DemoSpringRepository demoSpringRepository, JpaMapper jpaMapper) {
    return new JpaDemoRepository(demoSpringRepository, jpaMapper);
  }

  @Bean
  PaymentProviderRepository paymentProviderRepository(
      PaymentProviderSpringRepository springRepository) {
    return new JpaPaymentProviderRepository(springRepository);
  }
}
