package com.abnamro.assignment.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Value of the "state_event" request field that closes or reopens an issue. */
public enum StateEvent {
  @JsonProperty("close")
  CLOSE,

  @JsonProperty("reopen")
  REOPEN
}
