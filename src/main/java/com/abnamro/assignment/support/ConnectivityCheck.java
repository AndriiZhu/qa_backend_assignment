package com.abnamro.assignment.support;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.config.GitLabConfig;
import io.restassured.response.Response;
import java.io.IOException;

/**
 * Checks before the suite that the base URL, the token and the test project are usable, and
 * explains a failure in terms of the environment variable to fix. Messages never contain the token.
 */
public final class ConnectivityCheck {

  private final GitLabConfig config;
  private final IssuesClient client;

  public ConnectivityCheck(GitLabConfig config) {
    this.config = config;
    this.client = new IssuesClient(config);
  }

  /**
   * One request to the issues endpoint covers the host, the token, the project and the Issues
   * feature of the project at once.
   *
   * @throws IllegalStateException with the likely cause if GitLab cannot be used for the tests
   */
  public void verify() {
    int status = sendRequest().statusCode();
    if (status != HttpStatus.OK) {
      throw new IllegalStateException(
          "GitLab connectivity check failed with HTTP " + status + ": " + explain(status));
    }
  }

  private Response sendRequest() {
    try {
      return client.list();
    } catch (Exception exception) {
      // Rest Assured rethrows checked network errors (unknown host, connection refused)
      // without declaring them, so they can only be caught as Exception.
      if (exception instanceof IOException) {
        throw new IllegalStateException(
            "GitLab connectivity check failed: GITLAB_BASE_URL "
                + config.baseUrl()
                + " is not reachable",
            exception);
      }
      throw exception;
    }
  }

  private String explain(int status) {
    return switch (status) {
      case HttpStatus.UNAUTHORIZED ->
          "GITLAB_TOKEN is invalid, expired or revoked (OAuth2 access tokens expire after about"
              + " 2 hours)";
      case HttpStatus.FORBIDDEN ->
          "the token lacks the required scope, or the Issues feature is disabled in project "
              + config.projectId();
      case HttpStatus.NOT_FOUND ->
          "GITLAB_PROJECT_ID "
              + config.projectId()
              + " does not exist or the token owner has no access to it, or GITLAB_BASE_URL "
              + config.baseUrl()
              + " is not a GitLab instance";
      default -> "unexpected response from GITLAB_BASE_URL " + config.baseUrl();
    };
  }
}
