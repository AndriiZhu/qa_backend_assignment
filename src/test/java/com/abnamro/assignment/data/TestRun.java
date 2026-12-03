package com.abnamro.assignment.data;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Identifies the data of one test run. Every title starts with the same prefix, so data left behind
 * by an aborted run can be found and traced back to that run.
 */
public final class TestRun {

  private static final String PREFIX = "autotest-";
  private static final DateTimeFormatter RUN_ID_FORMAT =
      DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
  private static final String RUN_ID = LocalDateTime.now().format(RUN_ID_FORMAT);
  private static final AtomicInteger SEQUENCE = new AtomicInteger();

  private TestRun() {}

  /** Title that is unique within the run, for example "autotest-20261202-101500-3". */
  public static String uniqueTitle() {
    return PREFIX + RUN_ID + "-" + SEQUENCE.incrementAndGet();
  }
}
