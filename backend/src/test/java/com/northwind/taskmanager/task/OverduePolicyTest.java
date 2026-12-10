package com.northwind.taskmanager.task;

// Imports: the business-time config, JUnit (including parameterized tests), Java time.
import com.northwind.taskmanager.common.time.BusinessTimeProperties;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// JUnit: runs the same test with several inputs.
import org.junit.jupiter.params.ParameterizedTest;
// JUnit: inputs taken from enum values.
import org.junit.jupiter.params.provider.EnumSource;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;
// JDK: a fixed offset from UTC.
import java.time.ZoneOffset;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;

// Unit tests of the overdue rule: a task is overdue when its due DATE is before today (in Athens) and it is not DONE.
class OverduePolicyTest {

    /** 10:00 in Athens on 9 December 2026. */
    // A fixed "now": morning in Athens.
    private static final Instant MORNING = Instant.parse("2026-12-09T08:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    // The policy under test, frozen at MORNING.
    private final OverduePolicy policy = policyAt(MORNING);

    @Test
    @DisplayName("FR-45/A-01: an open task due yesterday is overdue")
    // Yesterday's due date on an open task: overdue.
    void pastDueIsOverdue() {
        assertThat(policy.isOverdue(TODAY.minusDays(1), TaskStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    @DisplayName("FR-45/A-01: a task due today is not overdue")
    // Due today: still on time.
    void dueTodayIsNotOverdue() {
        assertThat(policy.isOverdue(TODAY, TaskStatus.TODO)).isFalse();
    }

    @Test
    @DisplayName("FR-45/A-01: a task due in the future is not overdue")
    // Due tomorrow (even if blocked): not overdue.
    void futureIsNotOverdue() {
        assertThat(policy.isOverdue(TODAY.plusDays(1), TaskStatus.BLOCKED)).isFalse();
    }

    // Runs once for every TaskStatus value.
    @ParameterizedTest
    @EnumSource(TaskStatus.class)
    @DisplayName("FR-45/A-01: past due is overdue unless DONE")
    // A year past due is overdue for every status except DONE.
    void doneIsNeverOverdue(TaskStatus status) {
        assertThat(policy.isOverdue(TODAY.minusYears(1), status)).isEqualTo(status != TaskStatus.DONE);
    }

    @Test
    @DisplayName("NFR-15: today is decided in the business zone, not in UTC")
    // At 23:30 UTC it is already after midnight in Athens, so "today" has moved on and yesterday's tasks are overdue.
    void todayFollowsBusinessZone() {
        // 23:30 UTC on 9 December is already 01:30 on 10 December in Athens.
        OverduePolicy justAfterAthensMidnight = policyAt(Instant.parse("2026-12-09T23:30:00Z"));

        assertThat(justAfterAthensMidnight.isOverdue(TODAY, TaskStatus.TODO)).isTrue();
    }

    // Helper: builds the policy with a fixed clock and the Europe/Athens zone.
    private static OverduePolicy policyAt(Instant instant) {
        return new OverduePolicy(Clock.fixed(instant, ZoneOffset.UTC),
                new BusinessTimeProperties(ZoneId.of("Europe/Athens")));
    }
}
