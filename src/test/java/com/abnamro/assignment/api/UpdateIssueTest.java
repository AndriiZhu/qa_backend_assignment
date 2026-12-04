package com.abnamro.assignment.api;

import static com.abnamro.assignment.support.ApiErrorAssertions.assertApiError;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.data.IssueRequests;
import com.abnamro.assignment.data.UnknownIds;
import com.abnamro.assignment.model.Issue;
import com.abnamro.assignment.model.IssueRequest;
import com.abnamro.assignment.support.AllureSuiteLabels;
import com.abnamro.assignment.support.GitLabConnectivityExtension;
import com.abnamro.assignment.support.Schemas;
import com.abnamro.assignment.support.TestEpics;
import com.abnamro.assignment.support.TestIssues;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

@Epic(TestEpics.API_TESTS)
@Feature("Update issue")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("PUT /projects/:id/issues/:issue_iid")
class UpdateIssueTest {

  private static final IssuesClient CLIENT = new IssuesClient(GitLabConfig.fromEnvironment());

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(CLIENT);

  @Nested
  @DisplayName("with valid data")
  @Story("With valid data")
  class WithValidData {

    /**
     * One request changes several fields; the same response shows that they changed and that the
     * fields that were not sent kept their values (a partial update must not reset them).
     */
    @Test
    @DisplayName("should update several fields at once and keep the others")
    void shouldUpdateSeveralFieldsAndKeepOthers() {
      // Given
      Issue issue = TEST_ISSUES.createForTest();
      IssueRequest update = IssueRequests.severalFieldsUpdate(issue.title());

      // When
      Response response = CLIENT.update(issue.iid(), update);

      // Then
      Issue updated = response.as(Issue.class);
      assertSoftly(
          softly -> {
            softly.assertThat(response.statusCode()).as("status code").isEqualTo(HttpStatus.OK);
            softly.check(() -> response.then().body(matchesJsonSchemaInClasspath(Schemas.ISSUE)));
            softly.assertThat(updated.title()).as("title").isEqualTo(update.title());
            softly
                .assertThat(updated.description())
                .as("description")
                .isEqualTo(update.description());
            softly.assertThat(updated.dueDate()).as("due_date").isEqualTo(update.dueDate());
            softly
                .assertThat(updated.discussionLocked())
                .as("discussion_locked")
                .isEqualTo(update.discussionLocked());
            softly.assertThat(updated.state()).as("state, not sent").isEqualTo(issue.state());
            softly
                .assertThat(updated.confidential())
                .as("confidential, not sent")
                .isEqualTo(issue.confidential());
            softly.assertThat(updated.labels()).as("labels, not sent").isEqualTo(issue.labels());
          });
    }
  }

  /** A rejected update changes nothing, so these tests share one issue. */
  @Nested
  @DisplayName("with invalid data")
  @Story("With invalid data")
  class WithInvalidData {

    private static Issue sharedIssue;

    @BeforeAll
    static void createSharedIssue() {
      sharedIssue = TEST_ISSUES.createForClass();
    }

    /** The documentation requires at least one updatable attribute; an empty body is an error. */
    @Test
    @DisplayName("should return 400 when no updatable field is sent")
    void shouldRejectEmptyUpdate() {
      // When
      Response response = CLIENT.update(sharedIssue.iid(), IssueRequests.empty());

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "at least one parameter");
    }

    /** state_event accepts only "close" and "reopen". */
    @Test
    @DisplayName("should return 400 when the state event is not a known value")
    void shouldRejectUnknownStateEvent() {
      // When
      Response response = CLIENT.update(sharedIssue.iid(), IssueRequests.withUnknownStateEvent());

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "state_event");
    }

    /** An update of an iid that does not exist must not create an issue or succeed silently. */
    @Test
    @DisplayName("should return 404 for an unknown issue iid")
    void shouldReturnNotFoundForUnknownIid() {
      // When
      Response response = CLIENT.update(UnknownIds.ISSUE_IID, IssueRequests.close());

      // Then
      assertApiError(response, HttpStatus.NOT_FOUND, "Not Found");
    }
  }
}
