package cm.josias.payment.config;

import cm.josias.payment.application.usecase.TransactionalUseCase;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/** Applies Spring transactions at the infrastructure boundary around marked command use cases. */
@Configuration
public class TransactionalUseCaseConfiguration {

  @Bean
  public Advisor transactionalUseCaseAdvisor(PlatformTransactionManager transactionManager) {
    TransactionAttributeSource transactionAttributes =
        (method, targetClass) ->
            new DefaultTransactionAttribute(TransactionDefinition.PROPAGATION_REQUIRED);
    var transactionAdvice = new TransactionInterceptor(transactionManager, transactionAttributes);
    var pointcut = new AnnotationMatchingPointcut(TransactionalUseCase.class, true);
    return new DefaultPointcutAdvisor(pointcut, transactionAdvice);
  }
}
