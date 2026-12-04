package com.abnamro.assignment.api;

import com.abnamro.assignment.client.HttpStatus;
import com.abnamro.assignment.client.IssuesClient;
import com.abnamro.assignment.config.GitLabConfig;
import com.abnamro.assignment.support.AllureSuiteLabels;
import com.abnamro.assignment.support.GitLabConnectivityExtension;
import com.abnamro.assignment.support.TestEpics;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@Epic(TestEpics.API_TESTS)
@Feature("Connectivity")
@ExtendWith({GitLabConnectivityExtension.class, AllureSuiteLabels.class})
@DisplayName("GitLab connectivity")
class ConnectivityTest {

  private final IssuesClient client = new IssuesClient(GitLabConfig.fromEnvironment());

  /** The configured host, token and test project together allow reading the project's issues. */
  @Test
  @DisplayName("should list the test project's issues with the configured token")
  void shouldListIssuesOfTestProject() {
    // When
    Response response = client.list();

    // Then
    response.then().statusCode(HttpStatus.OK).contentType(ContentType.JSON);
  }
}
