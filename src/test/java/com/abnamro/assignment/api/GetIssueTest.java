package com.abnamro.assignment.api;

import static com.abnamro.assignment.support.ApiErrorAssertions.assertApiError;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.client.RequestSpecs;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.data.UnknownIds;
import com.abnamro.assignment.model.Issue;
import com.abnamro.assignment.support.AllureSuiteLabels;
import com.abnamro.assignment.support.GitLabConnectivityExtension;
import com.abnamro.assignment.support.Schemas;
import com.abnamro.assignment.support.TestEpics;
import com.abnamro.assignment.support.TestIssues;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

@Epic(TestEpics.API_TESTS)
@Feature("Get issue")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("GET /projects/:id/issues/:issue_iid")
class GetIssueTest {

  private static final GitLabConfig CONFIG = GitLabConfig.fromEnvironment();
  private static final IssuesClient CLIENT = new IssuesClient(CONFIG);

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(CLIENT);

  @Nested
  @DisplayName("for an existing issue")
  @Story("For an existing issue")
  class ForExistingIssue {

    /**
     * One request, all checks on its response. The read must return the stored issue, not a
     * different or partially filled one.
     */
    @Test
    @DisplayName("should return the issue as it was created")
    void shouldReturnCreatedIssue() {
      // Given
      Issue createdIssue = TEST_ISSUES.createForTest();

      // When
      Response response = CLIENT.get(createdIssue.iid());

      // Then
      assertSoftly(
          softly -> {
            softly.assertThat(response.statusCode()).as("status code").isEqualTo(HttpStatus.OK);
            softly.check(() -> response.then().body(matchesJsonSchemaInClasspath(Schemas.ISSUE)));
            softly.assertThat(response.as(Issue.class)).as("issue").isEqualTo(createdIssue);
          });
    }
  }

  @Nested
  @DisplayName("for an issue that does not exist")
  @Story("For an issue that does not exist")
  class ForUnknownIssue {

    /**
     * An iid that was never used in the project returns 404. The message reads "404 Not found",
     * unlike "404 Project Not Found" for projects.
     */
    // Fully qualified: the Allure annotation has the same name as the Issue model
    @io.qameta.allure.Issue("finding-3")
    @Test
    @DisplayName("should return 404 for an unknown issue iid")
    void shouldReturnNotFoundForUnknownIid() {
      // When
      Response response = CLIENT.get(UnknownIds.ISSUE_IID);

      // Then
      assertApiError(response, HttpStatus.NOT_FOUND, "Not Found");
    }

    /** The project is checked before the issue, so the error names the project. */
    @Test
    @DisplayName("should return 404 for an unknown project")
    void shouldReturnNotFoundForUnknownProject() {
      // Given
      IssuesClient clientForUnknownProject =
          new IssuesClient(RequestSpecs.authenticated(CONFIG), UnknownIds.PROJECT_ID);

      // When
      Response response = clientForUnknownProject.get(UnknownIds.ISSUE_IID);

      // Then
      assertApiError(response, HttpStatus.NOT_FOUND, "Project Not Found");
    }
  }

  @Nested
  @DisplayName("with an invalid issue iid")
  @Story("With an invalid issue iid")
  class WithInvalidIid {

    /** The iid is type-checked before any lookup, so a non-numeric value is a client error. */
    @Test
    @DisplayName("should return 400 when the iid is not a number")
    void shouldRejectNonNumericIid() {
      // When
      Response response = CLIENT.get(UnknownIds.NON_NUMERIC_ISSUE_IID);

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "issue_iid");
    }

    /**
     * A negative number passes the type check, so it is looked up like any other iid and not found.
     * It must not cause a server error.
     */
    @Test
    @DisplayName("should return 404 for a negative iid")
    void shouldReturnNotFoundForNegativeIid() {
      // When
      Response response = CLIENT.get(UnknownIds.NEGATIVE_ISSUE_IID);

      // Then
      assertApiError(response, HttpStatus.NOT_FOUND, "Not Found");
    }
  }
}
