package com.abnamro.assignment.client;

import static io.restassured.RestAssured.given;

import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.model.IssueRequest;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.util.Map;

/**
 * Thin client for the project issues endpoints. It only sends requests and returns the raw
 * response: assertions stay in the tests, so negative cases can check any status code.
 */
public final class IssuesClient {

  private static final String ISSUES_PATH = "/projects/{projectId}/issues";
  private static final String ISSUE_PATH = ISSUES_PATH + "/{issueIid}";
  private static final String ISSUE_SUBSCRIBE_PATH = ISSUE_PATH + "/subscribe";
  private static final String ISSUE_UNSUBSCRIBE_PATH = ISSUE_PATH + "/unsubscribe";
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
    return createWithBody(request);
  }

  /**
   * Sends a raw body, for invalid requests (missing fields, wrong values) that the typed {@link
   * IssueRequest} cannot express.
   */
  public Response create(Map<String, ?> rawBody) {
    return createWithBody(rawBody);
  }

  /** First page of the project's issues; also used as the pre-run connectivity check. */
  public Response list() {
    return given().spec(spec).pathParam(PROJECT_ID_PARAM, projectId).get(ISSUES_PATH);
  }

  public Response get(long issueIid) {
    return issueRequest(issueIid).get(ISSUE_PATH);
  }

  /**
   * Sends the iid path segment as given, for values that are not a valid iid, such as a non-numeric
   * one.
   */
  public Response get(String rawIssueIid) {
    return issueRequest(rawIssueIid).get(ISSUE_PATH);
  }

  public Response update(long issueIid, IssueRequest request) {
    return issueRequest(issueIid).body(request).put(ISSUE_PATH);
  }

  /** Sends a raw body, for invalid update requests that {@link IssueRequest} cannot express. */
  public Response update(long issueIid, Map<String, ?> rawBody) {
    return issueRequest(issueIid).body(rawBody).put(ISSUE_PATH);
  }

  public Response delete(long issueIid) {
    return issueRequest(issueIid).delete(ISSUE_PATH);
  }

  public Response subscribe(long issueIid) {
    return issueRequest(issueIid).post(ISSUE_SUBSCRIBE_PATH);
  }

  public Response unsubscribe(long issueIid) {
    return issueRequest(issueIid).post(ISSUE_UNSUBSCRIBE_PATH);
  }

  private Response createWithBody(Object body) {
    return given().spec(spec).pathParam(PROJECT_ID_PARAM, projectId).body(body).post(ISSUES_PATH);
  }

  private RequestSpecification issueRequest(Object issueIid) {
    return given()
        .spec(spec)
        .pathParam(PROJECT_ID_PARAM, projectId)
        .pathParam(ISSUE_IID_PARAM, issueIid);
  }
}
