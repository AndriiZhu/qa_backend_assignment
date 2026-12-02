package com.abnamro.assignment.client;

import static io.restassured.RestAssured.given;

import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.model.IssueRequest;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

/**
 * Thin client for the project issues endpoints. It only sends requests and returns the raw
 * response: assertions stay in the tests, so negative cases can check any status code.
 */
public final class IssuesClient {

  private static final String ISSUES_PATH = "/projects/{projectId}/issues";
  private static final String ISSUE_PATH = ISSUES_PATH + "/{issueIid}";
  private static final String PROJECT_ID_PARAM = "projectId";
  private static final String ISSUE_IID_PARAM = "issueIid";

  private final RequestSpecification spec;
  private final String projectId;

  /** Authenticated client for the configured test project. */
  public IssuesClient(GitLabConfig config) {
    this(RequestSpecs.authenticated(config), config.projectId());
  }

  /**
   * Client with a custom specification or project, for authentication and unknown-project tests.
   */
  public IssuesClient(RequestSpecification spec, String projectId) {
    this.spec = spec;
    this.projectId = projectId;
  }

  public Response create(IssueRequest request) {
    return given()
        .spec(spec)
        .pathParam(PROJECT_ID_PARAM, projectId)
        .body(request)
        .post(ISSUES_PATH);
  }

  /** First page of the project's issues; also used as the pre-run connectivity check. */
  public Response list() {
    return given().spec(spec).pathParam(PROJECT_ID_PARAM, projectId).get(ISSUES_PATH);
  }

  public Response get(long issueIid) {
    return issueRequest(issueIid).get(ISSUE_PATH);
  }

  public Response update(long issueIid, IssueRequest request) {
    return issueRequest(issueIid).body(request).put(ISSUE_PATH);
  }

  public Response delete(long issueIid) {
    return issueRequest(issueIid).delete(ISSUE_PATH);
  }

  private RequestSpecification issueRequest(long issueIid) {
    return given()
        .spec(spec)
        .pathParam(PROJECT_ID_PARAM, projectId)
        .pathParam(ISSUE_IID_PARAM, issueIid);
  }
}
