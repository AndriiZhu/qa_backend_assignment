package com.abnamro.assignment.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.data.IssueRequests;
import com.abnamro.assignment.model.Issue;
import com.abnamro.assignment.model.IssueRequest;
import com.abnamro.assignment.model.IssueState;
import com.abnamro.assignment.steps.IssueSteps;
import com.abnamro.assignment.support.AllureSuiteLabels;
import com.abnamro.assignment.support.GitLabConnectivityExtension;
import com.abnamro.assignment.support.TestEpics;
import com.abnamro.assignment.support.TestIssues;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

@Epic(TestEpics.E2E_TESTS)
@Feature("Issue lifecycle")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("Issue lifecycle")
class IssueLifecycleTest {

  private static final IssuesClient CLIENT = new IssuesClient(GitLabConfig.fromEnvironment());

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(CLIENT);

  private final IssueSteps steps = new IssueSteps(CLIENT, TEST_ISSUES);

  /**
   * The main user journey as one test, because each stage works on the state the previous one left
   * behind. Field-level checks belong to the API tests; this test verifies the flow. Every stage
   * checks its fields softly and fails before the next stage starts. Timestamps are compared with
   * each other, never with the local clock, so clock drift on the test machine cannot break it.
   */
  @Test
  @DisplayName("should create, read, update, close, reopen and delete an issue")
  void shouldTakeIssueThroughItsLifecycle() {
    // Create
    IssueRequest createRequest = IssueRequests.withUniqueTitle();
    Issue created = steps.create(createRequest);
    assertSoftly(
        softly -> {
          softly.assertThat(created.title()).as("title").isEqualTo(createRequest.title());
          softly
              .assertThat(created.description())
              .as("description")
              .isEqualTo(createRequest.description());
          softly.assertThat(created.state()).as("state").isEqualTo(IssueState.OPENED);
          softly.assertThat(created.closedAt()).as("closed_at").isNull();
        });

    // Read
    Issue read = steps.get(created.iid());
    assertThat(read).as("issue read back after create").isEqualTo(created);

    // Update
    IssueRequest updateRequest = IssueRequests.titleAndDescriptionUpdate(created.title());
    Issue updated = steps.update(created.iid(), updateRequest);
    assertSoftly(
        softly -> {
          softly.assertThat(updated.title()).as("title").isEqualTo(updateRequest.title());
          softly
              .assertThat(updated.description())
              .as("description")
              .isEqualTo(updateRequest.description());
          softly.assertThat(updated.state()).as("state").isEqualTo(IssueState.OPENED);
          softly
              .assertThat(updated.updatedAt())
              .as("updated_at")
              .isAfterOrEqualTo(created.updatedAt());
        });

    // Close
    Issue closed = steps.close(created.iid());
    assertSoftly(
        softly -> {
          softly.assertThat(closed.state()).as("state").isEqualTo(IssueState.CLOSED);
          softly
              .assertThat(closed.closedAt())
              .as("closed_at")
              .isNotNull()
              .isAfterOrEqualTo(created.createdAt());
        });

    // Reopen
    Issue reopened = steps.reopen(created.iid());
    assertSoftly(
        softly -> {
          softly.assertThat(reopened.state()).as("state").isEqualTo(IssueState.OPENED);
          softly.assertThat(reopened.closedAt()).as("closed_at").isNull();
        });

    // Delete
    steps.delete(created.iid());
    assertThat(steps.readStatus(created.iid()))
        .as("status code of a read after the delete")
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
