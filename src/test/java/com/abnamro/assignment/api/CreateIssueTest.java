package com.abnamro.assignment.api;

import static com.abnamro.assignment.support.ApiErrorAssertions.assertApiError;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.data.IssueRequests;
import com.abnamro.assignment.model.Issue;
import com.abnamro.assignment.model.IssueRequest;
import com.abnamro.assignment.model.IssueState;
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
@Feature("Create issue")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("POST /projects/:id/issues")
class CreateIssueTest {

  private static final GitLabConfig CONFIG = GitLabConfig.fromEnvironment();
  private static final IssuesClient CLIENT = new IssuesClient(CONFIG);

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(CLIENT);

  @Nested
  @DisplayName("with valid data")
  @Story("With valid data")
  class WithValidData {

    /**
     * One request, all checks on its response: status, contract, stored data and initial state.
     * Soft assertions report every failed check, not only the first one. Unicode, HTML and quote
     * characters must be stored as sent, not escaped or stripped.
     */
    @Test
    @DisplayName("should create the issue with the data sent")
    void shouldCreateIssueWithDataSent() {
      // Given
      IssueRequest request = IssueRequests.withUnicodeAndSpecialCharacters();

      // When
      Response response = CLIENT.create(request);
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      Issue issue = response.as(Issue.class);
      assertSoftly(
          softly -> {
            softly
                .assertThat(response.statusCode())
                .as("status code")
                .isEqualTo(HttpStatus.CREATED);
            softly.check(() -> response.then().body(matchesJsonSchemaInClasspath(Schemas.ISSUE)));
            softly.assertThat(issue.title()).as("title").isEqualTo(request.title());
            softly
                .assertThat(issue.description())
                .as("description")
                .isEqualTo(request.description());
            softly.assertThat(issue.state()).as("state").isEqualTo(IssueState.OPENED);
            softly.assertThat(issue.closedAt()).as("closed_at").isNull();
            softly
                .assertThat(String.valueOf(issue.projectId()))
                .as("project_id")
                .isEqualTo(CONFIG.projectId());
          });
    }
  }

  @Nested
  @DisplayName("with invalid data")
  @Story("With invalid data")
  class WithInvalidData {

    /** The title is the only required attribute. */
    @Test
    @DisplayName("should return 400 when the title is missing")
    void shouldRejectMissingTitle() {
      // When
      Response response = CLIENT.create(IssueRequests.withoutTitle());
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "title");
    }

    /** A title that is present but empty passes the parameter check and fails model validation. */
    @Test
    @DisplayName("should return 400 when the title is empty")
    void shouldRejectEmptyTitle() {
      // When
      Response response = CLIENT.create(IssueRequests.withEmptyTitle());
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "title");
    }

    /**
     * Only whitespace counts as blank for the presence check, so it is rejected like an empty title
     * instead of being stored as an issue without a visible title.
     */
    @Test
    @DisplayName("should return 400 when the title contains only whitespace")
    void shouldRejectWhitespaceOnlyTitle() {
      // When
      Response response = CLIENT.create(IssueRequests.withWhitespaceOnlyTitle());
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "title");
    }

    /** issue_type accepts only a fixed list of values. */
    @Test
    @DisplayName("should return 400 when the issue type is not a known value")
    void shouldRejectUnknownIssueType() {
      // When
      Response response = CLIENT.create(IssueRequests.withUnknownIssueType());
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "issue_type");
    }
  }

  /**
   * Documents observed behaviour, not the desired one: other invalid fields return 400, but an
   * invalid due date is accepted and dropped. See "Findings" in the README.
   */
  @Nested
  @DisplayName("with an invalid due date")
  @Story("With an invalid due date")
  class WithInvalidDueDate {

    /**
     * A value that is not a date still creates the issue, and the due date is stored as empty. The
     * test pins this behaviour, so a fix on GitLab's side makes it fail and gets noticed.
     */
    // Fully qualified: the Allure annotation has the same name as the Issue model
    @io.qameta.allure.Issue("FINDING-1")
    @Test
    @DisplayName("should silently drop a due date that is not a date")
    void shouldSilentlyDropInvalidDueDate() {
      // When
      Response response = CLIENT.create(IssueRequests.withDueDate(IssueRequests.NOT_A_DATE));
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      Issue issue = response.as(Issue.class);
      assertSoftly(
          softly -> {
            softly
                .assertThat(response.statusCode())
                .as("status code")
                .isEqualTo(HttpStatus.CREATED);
            softly.assertThat(issue.dueDate()).as("due_date").isNull();
          });
    }
  }

  /**
   * The 255-character limit comes from GitLab's issue model, not from the Issues API docs. Only
   * these two representative checks run here: length rules are cheaper to test at unit level.
   */
  @Nested
  @DisplayName("at the title length limit")
  @Story("At the title length limit")
  class AtTitleLengthLimit {

    /** The longest allowed title is stored in full, not truncated. */
    @Test
    @DisplayName("should accept a title of exactly 255 characters")
    void shouldAcceptTitleOfMaximumLength() {
      // Given
      IssueRequest request = IssueRequests.withTitleLength(IssueRequests.MAX_TITLE_LENGTH);

      // When
      Response response = CLIENT.create(request);
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      Issue issue = response.as(Issue.class);
      assertSoftly(
          softly -> {
            softly
                .assertThat(response.statusCode())
                .as("status code")
                .isEqualTo(HttpStatus.CREATED);
            softly.assertThat(issue.title()).as("title").isEqualTo(request.title());
          });
    }

    /** One character over the limit is rejected with an error that names the field. */
    @Test
    @DisplayName("should return 400 for a title of 256 characters")
    void shouldRejectTitleAboveMaximumLength() {
      // Given
      IssueRequest request = IssueRequests.withTitleLength(IssueRequests.MAX_TITLE_LENGTH + 1);

      // When
      Response response = CLIENT.create(request);
      TEST_ISSUES.deleteAfterEach(response);

      // Then
      assertApiError(response, HttpStatus.BAD_REQUEST, "title");
    }
  }
}
