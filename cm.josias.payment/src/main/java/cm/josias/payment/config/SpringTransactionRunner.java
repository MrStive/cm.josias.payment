package cm.josias.payment.config;

import cm.josias.payment.application.outbound.TransactionRunner;
import java.util.function.Supplier;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** {@link TransactionRunner} backed by Spring's {@link TransactionTemplate}. */
public class SpringTransactionRunner implements TransactionRunner {

  private final TransactionTemplate transactionTemplate;

  public SpringTransactionRunner(PlatformTransactionManager transactionManager) {
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  @Override
  public <T> T executeInTransaction(Supplier<T> action) {
    return transactionTemplate.execute(status -> action.get());
  }
}
