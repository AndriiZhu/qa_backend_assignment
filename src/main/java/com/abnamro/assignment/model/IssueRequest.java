package com.abnamro.assignment.model;

/**
 * Request body for creating and updating an issue. Null fields are not sent, so the same record
 * covers create, partial update, close and reopen. The due date is a plain string in the API's
 * YYYY-MM-DD format, so tests can also send values that are not valid dates.
 */
public record IssueRequest(
    String title,
    String description,
    String dueDate,
    Boolean discussionLocked,
    StateEvent stateEvent) {}
