package com.abnamro.assignment.steps;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.data.IssueRequests;
import com.abnamro.assignment.model.Issue;
import com.abnamro.assignment.model.IssueRequest;
import com.abnamro.assignment.support.TestIssues;
import io.qameta.allure.Step;
import io.restassured.response.Response;

/**
 * Business-level actions on an issue for scenario tests, each shown as one named step in the Allure
 * report. A step fails at once if the request does not succeed, because the next step of a scenario
 * depends on it; the scenario itself checks the returned data.
 *
 * <p>API tests do not use this class: they call {@link IssuesClient} directly, so they can check
 * any status code.
 */
public final class IssueSteps {

  private final IssuesClient client;
  private final TestIssues testIssues;

  public IssueSteps(IssuesClient client, TestIssues testIssues) {
    this.client = client;
    this.testIssues = testIssues;
  }

  /** Registers the issue for cleanup before checking the response, so it is deleted on failure. */
  @Step("Create an issue")
  public Issue create(IssueRequest request) {
    Response response = client.create(request);
    testIssues.deleteAfterEach(response);
    return extract(response, HttpStatus.CREATED);
  }

  @Step("Read issue {issueIid}")
  public Issue get(long issueIid) {
    return extract(client.get(issueIid), HttpStatus.OK);
  }

  @Step("Update issue {issueIid}")
  public Issue update(long issueIid, IssueRequest request) {
    return extract(client.update(issueIid, request), HttpStatus.OK);
  }

  @Step("Close issue {issueIid}")
  public Issue close(long issueIid) {
    return extract(client.update(issueIid, IssueRequests.close()), HttpStatus.OK);
  }

  @Step("Reopen issue {issueIid}")
  public Issue reopen(long issueIid) {
    return extract(client.update(issueIid, IssueRequests.reopen()), HttpStatus.OK);
  }

  @Step("Delete issue {issueIid}")
  public void delete(long issueIid) {
    client.delete(issueIid).then().statusCode(HttpStatus.NO_CONTENT);
  }

  /** Status code of a read, for checks that expect the issue to be gone. */
  @Step("Read the status of issue {issueIid}")
  public int readStatus(long issueIid) {
    return client.get(issueIid).statusCode();
  }

  private static Issue extract(Response response, int expectedStatus) {
    return response.then().statusCode(expectedStatus).extract().as(Issue.class);
  }
}
