package com.abnamro.assignment.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Issue returned by the API. Only the fields the tests check are modelled; paid-tier fields such as
 * weight and epic are deliberately left out so tests cannot depend on them. The due date stays a
 * string in YYYY-MM-DD format, so it compares directly with the value sent.
 */
public record Issue(
    long id,
    long iid,
    long projectId,
    String title,
    String description,
    IssueState state,
    String dueDate,
    Boolean discussionLocked,
    Boolean subscribed,
    boolean confidential,
    List<String> labels,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    OffsetDateTime closedAt,
    String webUrl) {}
