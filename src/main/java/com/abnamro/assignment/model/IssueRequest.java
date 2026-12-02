package com.abnamro.assignment.model;

/**
 * Request body for creating and updating an issue. Null fields are not sent, so the same record
 * covers create, partial update, close and reopen.
 */
public record IssueRequest(String title, String description, StateEvent stateEvent) {}
