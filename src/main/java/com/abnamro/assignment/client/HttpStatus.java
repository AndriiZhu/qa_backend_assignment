package com.abnamro.assignment.client;

/** HTTP status codes the GitLab API returns and the framework and tests check. */
public final class HttpStatus {

  public static final int OK = 200;
  public static final int UNAUTHORIZED = 401;
  public static final int FORBIDDEN = 403;
  public static final int NOT_FOUND = 404;

  private HttpStatus() {}
}
