package com.abnamro.assignment.support;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.restassured.response.Response;

/** Shared check for error responses, so every negative test asserts errors the same way. */
public final class ApiErrorAssertions {

  private ApiErrorAssertions() {}

  /**
   * Checks the status, the error body structure and a keyword that tells why the request failed,
   * reporting every failed check at once. The exact message text is not compared: it is GitLab's
   * wording, not part of the contract.
   */
  public static void assertApiError(Response response, int expectedStatus, String keyword) {
    assertSoftly(
        softly -> {
          softly.assertThat(response.statusCode()).as("status code").isEqualTo(expectedStatus);
          softly.check(() -> response.then().body(matchesJsonSchemaInClasspath(Schemas.ERROR)));
          softly.assertThat(response.asString()).as("error body").containsIgnoringCase(keyword);
        });
  }
}
