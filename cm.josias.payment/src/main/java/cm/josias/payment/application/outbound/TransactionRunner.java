package cm.josias.payment.application.outbound;

import java.util.function.Supplier;

/** Port executing short, explicit database transactions (used for two-phase provider flows). */
public interface TransactionRunner {

  <T> T executeInTransaction(Supplier<T> action);

  default void executeInTransaction(Runnable action) {
    executeInTransaction(
        () -> {
          action.run();
          return null;
        });
  }
}
