package com.abnamro.assignment.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Value of the issue "state" field in API responses. */
public enum IssueState {
  @JsonProperty("opened")
  OPENED,

  @JsonProperty("closed")
  CLOSED
}
