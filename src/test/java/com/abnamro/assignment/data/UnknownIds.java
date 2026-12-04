package com.abnamro.assignment.data;

/** Identifiers that match no issue or project on the GitLab instance, for the negative tests. */
public final class UnknownIds {

  /** Valid integer far above any internal issue ID a test project will ever reach. */
  public static final long ISSUE_IID = Integer.MAX_VALUE;

  /** Valid integer, but GitLab never assigns a negative iid. */
  public static final long NEGATIVE_ISSUE_IID = -1;

  /** Not an integer at all, so GitLab rejects it before looking for an issue. */
  public static final String NON_NUMERIC_ISSUE_IID = "abc";

  /** Valid project ID far above the IDs assigned on gitlab.com. */
  public static final String PROJECT_ID = String.valueOf(Integer.MAX_VALUE);

  private UnknownIds() {}
}
