package com.abnamro.assignment.api;

import static com.abnamro.assignment.support.ApiErrorAssertions.assertApiError;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.data.UnknownIds;
import com.abnamro.assignment.model.Issue;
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

@Epic(TestEpics.API_TESTS)
@Feature("Delete issue")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("DELETE /projects/:id/issues/:issue_iid")
class DeleteIssueTest {

  private static final IssuesClient CLIENT = new IssuesClient(GitLabConfig.fromEnvironment());

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(CLIENT);

  /**
   * 204 alone does not prove the deletion, so the test also reads the issue back; soft assertions
   * report both checks. The issue is still registered for cleanup in case the delete does not work.
   */
  @Test
  @DisplayName("should delete the issue so that it can no longer be read")
  void shouldDeleteIssue() {
    // Given
    Issue issue = TEST_ISSUES.createForTest();

    // When
    Response response = CLIENT.delete(issue.iid());

    // Then
    int statusAfterDelete = CLIENT.get(issue.iid()).statusCode();
    assertSoftly(
        softly -> {
          softly
              .assertThat(response.statusCode())
              .as("status code")
              .isEqualTo(HttpStatus.NO_CONTENT);
          softly.assertThat(response.asString()).as("body").isEmpty();
          softly
              .assertThat(statusAfterDelete)
              .as("status code of a read after the delete")
              .isEqualTo(HttpStatus.NOT_FOUND);
        });
  }

  /** An iid that was never used in the project returns 404, not a successful no-op. */
  @Test
  @DisplayName("should return 404 for an unknown issue iid")
  void shouldReturnNotFoundForUnknownIid() {
    // When
    Response response = CLIENT.delete(UnknownIds.ISSUE_IID);

    // Then
    assertApiError(response, HttpStatus.NOT_FOUND, "Not Found");
  }

  /**
   * A repeated delete, for example a client retry after a timeout, must report that the issue is
   * gone instead of succeeding again. The first delete is part of the setup, so only the second one
   * is checked.
   */
  @Test
  @DisplayName("should return 404 when the issue is already deleted")
  void shouldReturnNotFoundForDeletedIssue() {
    // Given
    Issue issue = TEST_ISSUES.createForTest();
    CLIENT.delete(issue.iid()).then().statusCode(HttpStatus.NO_CONTENT);

    // When
    Response response = CLIENT.delete(issue.iid());

    // Then
    assertApiError(response, HttpStatus.NOT_FOUND, "Not Found");
  }
}
