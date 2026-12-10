// Package of this file: com.northwind.taskmanager.support.
package com.northwind.taskmanager.support;

// Java time classes used by the fake clock.
import java.time.Clock;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;
// JDK: a fixed offset from UTC.
import java.time.ZoneOffset;

/** A clock that only moves when a test says so, for TTL and expiry tests. */
// final: not meant to be extended. Extends Clock so it can be injected wherever the app expects a Clock.
public final class MutableClock extends Clock {

    // The current "now" of this clock; it changes only through advance().
    private Instant instant;

    // Starts the clock at the given moment.
    public MutableClock(Instant start) {
        // Stores start in the field instant.
        this.instant = start;
    }

    // Moves time forward (tests use this to expire caches and make tasks overdue).
    public void advance(Duration duration) {
        // Move the clock forward.
        instant = instant.plus(duration);
    }

    // Replaces a method of the parent type or interface.
    @Override
    // What the application reads as "now".
    public Instant instant() {
        // Gives the value of instant back to the caller.
        return instant;
    }

    // Replaces a method of the parent type or interface.
    @Override
    // Always UTC, matching the application's clock.
    public ZoneId getZone() {
        // Gives back ZoneOffset.UTC.
        return ZoneOffset.UTC;
    }

    // Replaces a method of the parent type or interface.
    @Override
    // Not supported on purpose: a fixed zone keeps the tests predictable.
    public Clock withZone(ZoneId zone) {
        // Stops with the error UnsupportedOperationException("MutableClock is always UTC").
        throw new UnsupportedOperationException("MutableClock is always UTC");
    }
}
