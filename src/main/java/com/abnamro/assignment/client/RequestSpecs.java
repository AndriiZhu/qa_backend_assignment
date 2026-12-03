package com.abnamro.assignment.client;

import com.abnamro.assignment.config.GitLabConfig;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.LogConfig;
import io.restassured.config.ObjectMapperConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/** Builds the shared Rest Assured request specifications for the GitLab REST API. */
public final class RequestSpecs {

  private static final String AUTHORIZATION_HEADER = "Authorization";
  private static final String BEARER_PREFIX = "Bearer ";

  private RequestSpecs() {}

  /** Specification that sends the configured token as an OAuth2 Bearer token. */
  public static RequestSpecification authenticated(GitLabConfig config) {
    return baseBuilder(config)
        .addHeader(AUTHORIZATION_HEADER, BEARER_PREFIX + config.token())
        .build();
  }

  /** Specification without any credentials, for negative authentication tests. */
  public static RequestSpecification unauthenticated(GitLabConfig config) {
    return baseBuilder(config).build();
  }

  private static RequestSpecBuilder baseBuilder(GitLabConfig config) {
    return new RequestSpecBuilder()
        .setBaseUri(config.baseUrl())
        .setBasePath(GitLabConfig.API_BASE_PATH)
        .setContentType(ContentType.JSON)
        .setAccept(ContentType.JSON)
        .setConfig(restAssuredConfig())
        // Reads the header blacklist from LogConfig, so the token is masked in the report too
        .addFilter(new AllureRestAssured())
        // Added after the Allure filter, so the report shows the response of the retried request
        .addFilter(new RateLimitRetryFilter());
  }

  private static RestAssuredConfig restAssuredConfig() {
    LogConfig logConfig =
        LogConfig.logConfig()
            .blacklistHeader(AUTHORIZATION_HEADER)
            .enableLoggingOfRequestAndResponseIfValidationFails();
    ObjectMapperConfig objectMapperConfig =
        ObjectMapperConfig.objectMapperConfig()
            .jackson2ObjectMapperFactory((type, charset) -> objectMapper());
    return RestAssuredConfig.config().logConfig(logConfig).objectMapperConfig(objectMapperConfig);
  }

  /**
   * GitLab uses snake_case names and returns many fields the tests do not need (including paid-tier
   * fields), so unknown fields are ignored and only the fields under test are modelled.
   */
  private static ObjectMapper objectMapper() {
    return JsonMapper.builder()
        .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
        .defaultPropertyInclusion(
            JsonInclude.Value.construct(Include.NON_NULL, Include.USE_DEFAULTS))
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .addModule(new JavaTimeModule())
        .build();
  }
}
