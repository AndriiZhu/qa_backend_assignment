package com.abnamro.assignment.data;

import com.abnamro.assignment.model.IssueRequest;
import com.abnamro.assignment.model.StateEvent;
import java.util.Map;

/**
 * Request bodies used by the tests. Requests the typed {@link IssueRequest} can express use it; raw
 * maps are used only where it cannot, such as a missing title or an unknown enum value.
 */
public final class IssueRequests {

  public static final int MAX_TITLE_LENGTH = 255;

  /** Documented limit of the description attribute (1 MiB). */
  public static final int MAX_DESCRIPTION_LENGTH = 1_048_576;

  /** Not a date at all; see FINDING-1 in the README. */
  public static final String NOT_A_DATE = "not-a-date";

  private static final String TITLE_FIELD = "title";
  private static final String DESCRIPTION_FIELD = "description";
  private static final String ISSUE_TYPE_FIELD = "issue_type";
  private static final String STATE_EVENT_FIELD = "state_event";
  private static final String CONFIDENTIAL_FIELD = "confidential";

  private static final String DESCRIPTION = "Created by the automated API tests";
  private static final String UPDATED_TITLE_SUFFIX = " (updated)";
  private static final String UPDATED_DESCRIPTION = "Updated by the automated API tests";
  private static final String UPDATED_DUE_DATE = "2026-12-31";
  private static final String UNICODE_AND_SPECIAL_CHARACTERS = " Ünïcödé 测试 ✓ <b>&amp;</b> \"'";
  private static final String UNKNOWN_ENUM_VALUE = "not-a-valid-value";
  private static final String FILLER = "x";
  private static final String WHITESPACE_ONLY = "   ";

  /**
   * Rejected by GitLab's boolean type check. Not "yes": GitLab accepts it as true (see FINDING-4).
   */
  private static final String NOT_A_BOOLEAN = "not-a-boolean";

  private IssueRequests() {}

  public static IssueRequest withUniqueTitle() {
    return new IssueRequest(TestRun.uniqueTitle(), DESCRIPTION, null, null, null);
  }

  /** Title and description with unicode, HTML and quote characters, to check they are kept. */
  public static IssueRequest withUnicodeAndSpecialCharacters() {
    return new IssueRequest(
        TestRun.uniqueTitle() + UNICODE_AND_SPECIAL_CHARACTERS,
        DESCRIPTION + UNICODE_AND_SPECIAL_CHARACTERS,
        null,
        null,
        null);
  }

  /** Unique title padded to exactly the given length. */
  public static IssueRequest withTitleLength(int length) {
    String uniqueTitle = TestRun.uniqueTitle();
    return new IssueRequest(
        uniqueTitle + FILLER.repeat(length - uniqueTitle.length()), null, null, null, null);
  }

  /** Update that sets only the description, filled to exactly the given length. */
  public static IssueRequest descriptionUpdate(int length) {
    return new IssueRequest(null, FILLER.repeat(length), null, null, null);
  }

  public static IssueRequest withDueDate(String dueDate) {
    return new IssueRequest(TestRun.uniqueTitle(), null, dueDate, null, null);
  }

  /**
   * Changes title, description, due date and discussion lock in one request; the state and all
   * other fields are not sent.
   */
  public static IssueRequest severalFieldsUpdate(String currentTitle) {
    return new IssueRequest(
        currentTitle + UPDATED_TITLE_SUFFIX, UPDATED_DESCRIPTION, UPDATED_DUE_DATE, true, null);
  }

  /** Changes only the title and the description, for the end-to-end scenario. */
  public static IssueRequest titleAndDescriptionUpdate(String currentTitle) {
    return new IssueRequest(
        currentTitle + UPDATED_TITLE_SUFFIX, UPDATED_DESCRIPTION, null, null, null);
  }

  public static IssueRequest close() {
    return new IssueRequest(null, null, null, null, StateEvent.CLOSE);
  }

  public static IssueRequest reopen() {
    return new IssueRequest(null, null, null, null, StateEvent.REOPEN);
  }

  public static Map<String, Object> withoutTitle() {
    return Map.of(DESCRIPTION_FIELD, DESCRIPTION);
  }

  public static Map<String, Object> withEmptyTitle() {
    return Map.of(TITLE_FIELD, "");
  }

  public static Map<String, Object> withWhitespaceOnlyTitle() {
    return Map.of(TITLE_FIELD, WHITESPACE_ONLY);
  }

  public static Map<String, Object> withUnknownIssueType() {
    return Map.of(TITLE_FIELD, TestRun.uniqueTitle(), ISSUE_TYPE_FIELD, UNKNOWN_ENUM_VALUE);
  }

  public static Map<String, Object> withUnknownStateEvent() {
    return Map.of(STATE_EVENT_FIELD, UNKNOWN_ENUM_VALUE);
  }

  public static Map<String, Object> withNonBooleanConfidential() {
    return Map.of(CONFIDENTIAL_FIELD, NOT_A_BOOLEAN);
  }

  /** Update request without any updatable field. */
  public static Map<String, Object> empty() {
    return Map.of();
  }
}
