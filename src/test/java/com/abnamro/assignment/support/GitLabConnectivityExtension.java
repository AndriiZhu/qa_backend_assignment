package com.abnamro.assignment.support;

import com.abnamro.assignment.config.GitLabConfig;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store;

/**
 * Runs {@link ConnectivityCheck} before the first test class that uses this extension. If the check
 * fails, every test class fails with the same clear message instead of with many unrelated HTTP
 * errors. Failing (not skipping) keeps a broken environment visible in CI.
 */
public final class GitLabConnectivityExtension implements BeforeAllCallback {

  private static final Namespace NAMESPACE = Namespace.create(GitLabConnectivityExtension.class);
  private static final String OUTCOME_KEY = "outcome";

  @Override
  public void beforeAll(ExtensionContext context) {
    // The root context lives for the whole test run, so its store holds one outcome shared by all
    // test classes: the check sends a single request per run, not one per class.
    Store store = context.getRoot().getStore(NAMESPACE);
    store.getOrComputeIfAbsent(OUTCOME_KEY, key -> runCheck(), Outcome.class).rethrowIfFailed();
  }

  private static Outcome runCheck() {
    try {
      new ConnectivityCheck(GitLabConfig.fromEnvironment()).verify();
      return new Outcome(null);
    } catch (IllegalStateException failure) {
      return new Outcome(failure);
    }
  }

  /** Result of the check; a failure is kept so that later test classes fail with it too. */
  private record Outcome(IllegalStateException failure) {

    void rethrowIfFailed() {
      if (failure != null) {
        throw failure;
      }
    }
  }
}
