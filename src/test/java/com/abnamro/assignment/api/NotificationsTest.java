package com.abnamro.assignment.api;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.client.RequestSpecs;
import com.abnamro.assignment.config.GitLabConfig;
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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

@Epic(TestEpics.API_TESTS)
@Feature("Notifications. Subscribe to issue")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("POST /projects/:id/issues/:issue_iid/subscribe and /unsubscribe")
class NotificationsTest {

  private static final GitLabConfig CONFIG = GitLabConfig.fromEnvironment();

  private static final IssuesClient CLIENT = new IssuesClient(CONFIG);

  @RegisterExtension static final TestIssues TEST_ISSUES = new TestIssues(CLIENT);

  @Nested
  @DisplayName("by default")
  @Story("Subscribed status by default")
  class DefaultSubscribedStatus {
    private static Issue issue;

    @BeforeAll
    static void createIssue() {
      // Given
      issue = TEST_ISSUES.createForClass();
    }

    @Test
    @DisplayName("should be subscribed for the issue creator")
    void shouldBeSubscribedForTheIssueCreator() {
      // When
      Response response = CLIENT.get(issue.iid());
      Issue fetched = response.as(Issue.class);

      // Then
      assertSoftly(
          softly -> {
            softly.assertThat(response.statusCode()).as("status code").isEqualTo(HttpStatus.OK);
            softly.assertThat(fetched.subscribed()).as("subscribed").isTrue();
          });
    }

    @Test
    @DisplayName(
        "should return 304 when subscribing to an issue the author is subscribed to by default")
    void shouldReturn304ForAttemptToSubscribeOnTheSubscribedIssue() {
      // When
      Response response = CLIENT.subscribe(issue.iid());

      // Then
      assertThat(response.statusCode()).as("status code").isEqualTo(HttpStatus.NOT_MODIFIED);
    }

    /** This test will work on public project only. */
    @Test
    @DisplayName("should be unsubscribed for unauthenticated user")
    void shouldBeUnsubscribedForUnauthenticatedUser() {
      // Given
      IssuesClient anonymousClient =
          new IssuesClient(RequestSpecs.unauthenticated(CONFIG), CONFIG.projectId());

      // When
      Response response = anonymousClient.get(issue.iid());
      Issue fetched = response.as(Issue.class);

      // Then
      assertSoftly(
          softly -> {
            softly.assertThat(response.statusCode()).as("status code").isEqualTo(HttpStatus.OK);
            softly.assertThat(fetched.subscribed()).as("subscribed").isFalse();
          });
    }
  }

  @Nested
  @DisplayName("when unsubscribing")
  @Story("Unsubscribe an issue")
  class WhenUnsubscribing {
    private Issue issue;

    @BeforeEach
    void createIssue() {
      // Given
      issue = TEST_ISSUES.createForTest();
    }

    @Test
    @DisplayName("should unsubscribe from a subscribed issue")
    void shouldUnsubscribeSubscribedIssue() {
      // When
      Response unsubscribeResponse = CLIENT.unsubscribe(issue.iid());
      Issue fetchedUnsubscribed = unsubscribeResponse.as(Issue.class);

      // Then
      assertSoftly(
          softly -> {
            softly.check(
                () -> unsubscribeResponse.then().body(matchesJsonSchemaInClasspath(Schemas.ISSUE)));
            softly
                .assertThat(unsubscribeResponse.statusCode())
                .as("status code")
                .isEqualTo(HttpStatus.CREATED);
            softly.assertThat(fetchedUnsubscribed.subscribed()).as("subscribed").isFalse();
          });
    }

    @Test
    @DisplayName("should return 304 for duplicated unsubscribe")
    void shouldReturn304ForDuplicatedUnsubscribe() {
      // When
      CLIENT.unsubscribe(issue.iid()).then().statusCode(HttpStatus.CREATED);
      Response unsubscribeResponse = CLIENT.unsubscribe(issue.iid());

      // Then
      assertThat(unsubscribeResponse.statusCode())
          .as("status code")
          .isEqualTo(HttpStatus.NOT_MODIFIED);
    }
  }

  @Nested
  @DisplayName("when subscribing")
  @Story("Subscribe an issue")
  class WhenSubscribing {
    private Issue issue;

    @BeforeEach
    void createUnsubscribedIssue() {
      // Given
      issue = TEST_ISSUES.createForTest();
      CLIENT.unsubscribe(issue.iid()).then().statusCode(HttpStatus.CREATED);
    }

    @Test
    @DisplayName("should subscribe to an unsubscribed issue")
    void shouldSubscribeUnsubscribedIssue() {
      // When
      Response subscribeResponse = CLIENT.subscribe(issue.iid());
      Issue issueSubscribed = subscribeResponse.as(Issue.class);

      // Then
      assertSoftly(
          softly -> {
            softly.check(
                () -> subscribeResponse.then().body(matchesJsonSchemaInClasspath(Schemas.ISSUE)));
            softly
                .assertThat(subscribeResponse.statusCode())
                .as("status code")
                .isEqualTo(HttpStatus.CREATED);
            softly.assertThat(issueSubscribed.subscribed()).as("subscribed").isTrue();
          });
    }

    @Test
    @DisplayName("should return 304 for duplicated subscribe")
    void shouldReturn304ForDuplicatedSubscribe() {
      // When
      CLIENT.subscribe(issue.iid()).then().statusCode(HttpStatus.CREATED);
      Response subscribeResponse = CLIENT.subscribe(issue.iid());

      // Then
      assertThat(subscribeResponse.statusCode())
          .as("status code")
          .isEqualTo(HttpStatus.NOT_MODIFIED);
    }
  }
}
