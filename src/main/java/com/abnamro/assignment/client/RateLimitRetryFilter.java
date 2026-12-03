package com.abnamro.assignment.client;

import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Duration;

/**
 * Retries a request once when GitLab answers 429 Too Many Requests, after the wait time from the
 * Retry-After header. Retrying is safe for every method, POST included: a 429 means the request was
 * rejected before it was processed. A second 429 is returned to the test, so a real rate limit
 * problem still fails the run instead of being hidden.
 */
public final class RateLimitRetryFilter implements Filter {

  private static final Logger LOGGER = System.getLogger(RateLimitRetryFilter.class.getName());
  private static final String RETRY_AFTER_HEADER = "Retry-After";

  /** Upper bound for one wait, so a large header value cannot stall the run. */
  private static final Duration MAX_WAIT = Duration.ofSeconds(60);

  @Override
  public Response filter(
      FilterableRequestSpecification request,
      FilterableResponseSpecification response,
      FilterContext context) {
    Response first = context.next(request, response);
    if (first.statusCode() != HttpStatus.TOO_MANY_REQUESTS) {
      return first;
    }
    Duration wait = waitTime(first.header(RETRY_AFTER_HEADER));
    // Only the method and the URI are logged: the token is sent in a header, never in the URI
    LOGGER.log(
        Level.WARNING,
        "HTTP 429 for {0} {1}: retrying once after {2} s",
        request.getMethod(),
        request.getURI(),
        wait.toSeconds());
    try {
      Thread.sleep(wait.toMillis());
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      return first;
    }
    return context.next(request, response);
  }

  /**
   * Uses the header value in seconds, limited to 0..MAX_WAIT. Waits the maximum if the header is
   * missing or not a number of seconds (the HTTP-date form is not used by GitLab).
   */
  private static Duration waitTime(String retryAfter) {
    if (retryAfter == null) {
      return MAX_WAIT;
    }
    try {
      long seconds = Long.parseLong(retryAfter.trim());
      return Duration.ofSeconds(Math.min(Math.max(seconds, 0), MAX_WAIT.toSeconds()));
    } catch (NumberFormatException notSeconds) {
      return MAX_WAIT;
    }
  }
}
