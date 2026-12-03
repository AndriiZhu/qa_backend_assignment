package com.abnamro.assignment.support;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.data.IssueRequests;
import com.abnamro.assignment.model.Issue;
import io.restassured.response.Response;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Creates the issues a test class needs and deletes them again, also when a test fails. Register it
 * on a static field with {@code @RegisterExtension}: issues created for the class are deleted after
 * all its tests, issues created for one test right after that test.
 *
 * <p>Tests that change an issue get a fresh one; negative tests that only need an existing issue
 * share one per class, which keeps the number of issues per run low (gitlab.com spam protection).
 */
public final class TestIssues implements AfterEachCallback, AfterAllCallback {

  private final IssuesClient client;
  private final List<Long> deleteAfterEach = new ArrayList<>();
  private final List<Long> deleteAfterAll = new ArrayList<>();

  public TestIssues(IssuesClient client) {
    this.client = client;
  }

  /** Issue shared by the read-only tests of a class; fails the setup if it cannot be created. */
  public Issue createForClass() {
    Response response = client.create(IssueRequests.withUniqueTitle());
    register(response, deleteAfterAll);
    return extractCreated(response);
  }

  /** Fresh issue for a test that changes it; fails the test if it cannot be created. */
  public Issue createForTest() {
    Response response = client.create(IssueRequests.withUniqueTitle());
    deleteAfterEach(response);
    return extractCreated(response);
  }

  /**
   * Deletes the issue after the current test if the create request succeeded. Negative tests call
   * it too: if GitLab wrongly accepts an invalid request, the test fails and the issue is removed.
   */
  public void deleteAfterEach(Response createResponse) {
    register(createResponse, deleteAfterEach);
  }

  @Override
  public void afterEach(ExtensionContext context) {
    deleteAll(deleteAfterEach);
  }

  /**
   * JUnit also calls this after every {@code @Nested} class, because nested classes inherit the
   * extension. Class-level issues are deleted only after the top-level class, since an issue
   * created there can still be in use by the next nested class.
   */
  @Override
  public void afterAll(ExtensionContext context) {
    boolean isTopLevelClass = context.getRequiredTestClass().getEnclosingClass() == null;
    if (isTopLevelClass) {
      deleteAll(deleteAfterAll);
    }
  }

  private static void register(Response createResponse, List<Long> issueIids) {
    if (createResponse.statusCode() == HttpStatus.CREATED) {
      issueIids.add(createResponse.as(Issue.class).iid());
    }
  }

  private static Issue extractCreated(Response response) {
    return response.then().statusCode(HttpStatus.CREATED).extract().as(Issue.class);
  }

  /**
   * Tries every issue and fails once at the end, so one failed delete does not leave the others
   * behind. A 404 is accepted: the delete tests remove their issue themselves.
   */
  private void deleteAll(List<Long> issueIids) {
    List<String> failures = new ArrayList<>();
    for (long issueIid : issueIids) {
      int status = client.delete(issueIid).statusCode();
      if (status != HttpStatus.NO_CONTENT && status != HttpStatus.NOT_FOUND) {
        failures.add("iid " + issueIid + " (HTTP " + status + ")");
      }
    }
    issueIids.clear();
    if (!failures.isEmpty()) {
      throw new IllegalStateException(
          "Could not delete test issues: " + String.join(", ", failures));
    }
  }
}
