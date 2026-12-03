package com.abnamro.assignment.data;

/** Identifiers that do not exist on the GitLab instance, for the "not found" tests. */
public final class UnknownIds {

  /** Valid integer far above any internal issue ID a test project will ever reach. */
  public static final long ISSUE_IID = Integer.MAX_VALUE;

  /** Valid project ID far above the IDs assigned on gitlab.com. */
  public static final String PROJECT_ID = String.valueOf(Integer.MAX_VALUE);

  private UnknownIds() {}
}
