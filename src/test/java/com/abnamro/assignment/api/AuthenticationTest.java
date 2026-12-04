package com.abnamro.assignment.api;

import static com.abnamro.assignment.support.ApiErrorAssertions.assertApiError;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.client.RequestSpecs;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.data.IssueRequests;
import com.abnamro.assignment.support.AllureSuiteLabels;
import com.abnamro.assignment.support.GitLabConnectivityExtension;
import com.abnamro.assignment.support.TestEpics;
import com.abnamro.assignment.support.TestIssues;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

/**
 * Uses the create endpoint: the test project is public, so anonymous reads succeed and only a write
 * proves that a token is required.
 */
@Epic(TestEpics.API_TESTS)
@Feature("Authentication")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("Authentication on POST /projects/:id/issues")
class AuthenticationTest {

  /** Clearly fake value, so no part of the real token can appear in reports. */
  private static final String INVALID_TOKEN = "invalid-token";

  private static final GitLabConfig CONFIG = GitLabConfig.fromEnvironment();

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(new IssuesClient(CONFIG));

  /**
   * Without a token GitLab must refuse the write, not treat the caller as an anonymous user. The
   * response is registered for cleanup in case the issue is created anyway.
   */
  @Test
  @DisplayName("should return 401 when no token is sent")
  void shouldRejectRequestWithoutToken() {
    // Given
    IssuesClient anonymousClient =
        new IssuesClient(RequestSpecs.unauthenticated(CONFIG), CONFIG.projectId());

    // When
    Response response = anonymousClient.create(IssueRequests.withUniqueTitle());
    TEST_ISSUES.deleteAfterEach(response);

    // Then
    assertApiError(response, HttpStatus.UNAUTHORIZED, "Unauthorized");
  }

  /**
   * A token that GitLab does not know must be rejected the same way as a missing one, not fall back
   * to anonymous access.
   */
  @Test
  @DisplayName("should return 401 when the token is invalid")
  void shouldRejectInvalidToken() {
    // Given
    GitLabConfig configWithInvalidToken =
        new GitLabConfig(CONFIG.baseUrl(), CONFIG.projectId(), INVALID_TOKEN);
    IssuesClient clientWithInvalidToken = new IssuesClient(configWithInvalidToken);

    // When
    Response response = clientWithInvalidToken.create(IssueRequests.withUniqueTitle());
    TEST_ISSUES.deleteAfterEach(response);

    // Then
    assertApiError(response, HttpStatus.UNAUTHORIZED, "Unauthorized");
  }
}
