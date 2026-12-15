package com.ghostchu.quickshop.util.performance;

import com.ghostchu.quickshop.util.logger.Log;
import java.time.Duration;
import java.time.Instant;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PerfMonitor implements AutoCloseable {

  private final String name;
  private final Instant startTime;
  @Nullable private final Duration exceptedDuration;
  private final Log.Caller caller;
  @Nullable private String context;

  public PerfMonitor(@NotNull final String name) {

    this.caller = Log.Caller.create();
    this.name = name;
    this.startTime = Instant.now();
    this.exceptedDuration = null;
  }

  public PerfMonitor(@NotNull final String name, @NotNull final Duration exceptedDuration) {

    this.caller = Log.Caller.create();
    this.name = name;
    this.startTime = Instant.now();
    this.exceptedDuration = exceptedDuration;
  }

  @Nullable
  public Duration getExceptedDuration() {

    return exceptedDuration;
  }

  @NotNull
  public Instant getStartTime() {

    return startTime;
  }

  @NotNull
  public String getName() {

    return name;
  }

  public void setContext(@Nullable final String context) {

    this.context = context;
  }

  @Override
  public void close() {

    final Duration passedDuration = getTimePassed();
    final String passed = passedDuration.toMillis() + "ms";
    final StringBuilder messageBuilder = new StringBuilder();
    messageBuilder.append("The task [").append(name).append("] ");
    if (context != null) {
      messageBuilder.append("(").append(context).append(") ");
    }
    messageBuilder.append("has finished in ").append(passed).append(".");
    Level level = Level.INFO;
    if (isReachedLimit()) {
      messageBuilder
          .append(" OVER LIMIT! The expected time cost should less than ")
          .append(exceptedDuration.toMillis())
          .append("ms.");
      level = Level.WARNING;
    }
    Log.performance(level, messageBuilder.toString(), caller);
  }

  @NotNull
  public Duration getTimePassed() {

    return Duration.between(startTime, Instant.now());
  }

  public boolean isReachedLimit() {

    if (exceptedDuration == null) {
      return false;
    }
    return getTimePassed().compareTo(exceptedDuration) > 0;
  }
}
