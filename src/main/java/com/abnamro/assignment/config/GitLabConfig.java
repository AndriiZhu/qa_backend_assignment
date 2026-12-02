package com.abnamro.assignment.config;

/**
 * Connection settings for the GitLab instance under test, read from environment variables only, so
 * that no secret is ever stored in the repository.
 */
public record GitLabConfig(String baseUrl, String projectId, String token) {

  /** REST API path appended to the host; the base URL variable must not contain it. */
  public static final String API_BASE_PATH = "/api/v4";

  private static final String BASE_URL_VARIABLE = "GITLAB_BASE_URL";
  private static final String PROJECT_ID_VARIABLE = "GITLAB_PROJECT_ID";
  private static final String TOKEN_VARIABLE = "GITLAB_TOKEN";
  private static final String TRAILING_SLASHES = "/+$";

  public static GitLabConfig fromEnvironment() {
    return new GitLabConfig(
        requireHostOnly(requireVariable(BASE_URL_VARIABLE)),
        requireVariable(PROJECT_ID_VARIABLE),
        requireVariable(TOKEN_VARIABLE));
  }

  /** Fails fast instead of sending every request to a doubled path such as /api/v4/api/v4. */
  private static String requireHostOnly(String baseUrl) {
    if (baseUrl.replaceAll(TRAILING_SLASHES, "").endsWith(API_BASE_PATH)) {
      throw new IllegalStateException(
          BASE_URL_VARIABLE
              + " must contain only the host, for example https://gitlab.com, without "
              + API_BASE_PATH);
    }
    return baseUrl;
  }

  private static String requireVariable(String name) {
    String value = System.getenv(name);
    if (value == null || value.isBlank()) {
      throw new IllegalStateException("Environment variable " + name + " is not set");
    }
    return value;
  }

  /** Overrides the generated record toString so the token never ends up in logs or reports. */
  @Override
  public String toString() {
    return "GitLabConfig[baseUrl=" + baseUrl + ", projectId=" + projectId + ", token=***]";
  }
}
