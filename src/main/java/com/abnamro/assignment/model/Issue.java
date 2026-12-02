package com.abnamro.assignment.model;

import java.time.OffsetDateTime;

/**
 * Issue returned by the API. Only the fields the tests check are modelled; paid-tier fields such as
 * weight and epic are deliberately left out so tests cannot depend on them.
 */
public record Issue(
    long id,
    long iid,
    long projectId,
    String title,
    String description,
    IssueState state,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    OffsetDateTime closedAt,
    String webUrl) {}
