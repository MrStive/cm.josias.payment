package cm.josias.payment.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.usecase.TransactionalUseCase;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

class TransactionalUseCaseConfigurationTest {

  @Test
  void markedCommandRunsInsideATransactionAndCommitsOnSuccess() {
    try (var context = new AnnotationConfigApplicationContext(TestConfiguration.class)) {
      var command = context.getBean(MarkedCommand.class);
      var transactionManager = context.getBean(RecordingTransactionManager.class);

      command.execute(false);

      assertThat(AopUtils.isAopProxy(command)).isTrue();
      assertThat(transactionManager.begins()).isEqualTo(1);
      assertThat(transactionManager.commits()).isEqualTo(1);
      assertThat(transactionManager.rollbacks()).isZero();
    }
  }

  @Test
  void markedCommandRollsBackWhenItFails() {
    try (var context = new AnnotationConfigApplicationContext(TestConfiguration.class)) {
      var command = context.getBean(MarkedCommand.class);
      var transactionManager = context.getBean(RecordingTransactionManager.class);

      assertThatThrownBy(() -> command.execute(true)).isInstanceOf(IllegalStateException.class);

      assertThat(transactionManager.begins()).isEqualTo(1);
      assertThat(transactionManager.commits()).isZero();
      assertThat(transactionManager.rollbacks()).isEqualTo(1);
    }
  }

  @Configuration
  @EnableTransactionManagement
  @EnableAspectJAutoProxy
  @Import(TransactionalUseCaseConfiguration.class)
  public static class TestConfiguration {

    @Bean
    RecordingTransactionManager transactionManager() {
      return new RecordingTransactionManager();
    }

    @Bean
    MarkedCommand markedCommand() {
      return new MarkedCommand();
    }
  }

  @TransactionalUseCase
  public static class MarkedCommand {
    public void execute(boolean fail) {
      if (fail) {
        throw new IllegalStateException("rollback");
      }
    }
  }

  static class RecordingTransactionManager extends AbstractPlatformTransactionManager {

    private final AtomicInteger begins = new AtomicInteger();
    private final AtomicInteger commits = new AtomicInteger();
    private final AtomicInteger rollbacks = new AtomicInteger();

    @Override
    protected Object doGetTransaction() {
      return new Object();
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
      begins.incrementAndGet();
    }

    @Override
    protected void doCommit(DefaultTransactionStatus status) {
      commits.incrementAndGet();
    }

    @Override
    protected void doRollback(DefaultTransactionStatus status) {
      rollbacks.incrementAndGet();
    }

    int begins() {
      return begins.get();
    }

    int commits() {
      return commits.get();
    }

    int rollbacks() {
      return rollbacks.get();
    }
  }
}
