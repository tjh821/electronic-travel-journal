package com.traveljournal.common;

import com.traveljournal.common.persistence.JournalStore;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Short, account-serialized write transactions for background jobs.
 *
 * <p>A transaction opened here must only wrap fast local DB work. External HTTP calls (image
 * generation, AMap, OSS uploads) must happen BEFORE entering these helpers, so the account row
 * lock is never held across network waits. Other requests for the same account (including
 * concurrent writes and task cancellation) stay unblocked while a background job is waiting on a
 * remote service.</p>
 */
@Component
public class AccountTx {

  private static volatile AccountTx instance;

  private final TransactionTemplate template;
  private final JournalStore db;

  public AccountTx(PlatformTransactionManager txManager, JournalStore db) {
    var t = new TransactionTemplate(txManager);
    t.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    t.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    this.template = t;
    this.db = db;
    instance = this;
  }

  /** Runs {@code work} in a short transaction holding the account row lock, then commits. */
  public static <T> T call(String user, Supplier<T> work) {
    var self = instance;
    if (self == null) throw new IllegalStateException("AccountTx not initialized");
    return self.template.execute(status -> {
      if (user != null && !user.isEmpty()) self.db.lockAccount(user);
      return work.get();
    });
  }

  public static void run(String user, Runnable work) {
    call(user, () -> {
      work.run();
      return null;
    });
  }
}
