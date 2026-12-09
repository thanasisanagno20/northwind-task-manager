package com.northwind.taskmanager.task;

import com.northwind.taskmanager.common.time.BusinessTimeProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class OverduePolicyTest {

    /** 10:00 in Athens on 9 December 2026. */
    private static final Instant MORNING = Instant.parse("2026-12-09T08:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    private final OverduePolicy policy = policyAt(MORNING);

    @Test
    @DisplayName("FR-45/A-01: an open task due yesterday is overdue")
    void pastDueIsOverdue() {
        assertThat(policy.isOverdue(TODAY.minusDays(1), TaskStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    @DisplayName("FR-45/A-01: a task due today is not overdue")
    void dueTodayIsNotOverdue() {
        assertThat(policy.isOverdue(TODAY, TaskStatus.TODO)).isFalse();
    }

    @Test
    @DisplayName("FR-45/A-01: a task due in the future is not overdue")
    void futureIsNotOverdue() {
        assertThat(policy.isOverdue(TODAY.plusDays(1), TaskStatus.BLOCKED)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(TaskStatus.class)
    @DisplayName("FR-45/A-01: past due is overdue unless DONE")
    void doneIsNeverOverdue(TaskStatus status) {
        assertThat(policy.isOverdue(TODAY.minusYears(1), status)).isEqualTo(status != TaskStatus.DONE);
    }

    @Test
    @DisplayName("NFR-15: today is decided in the business zone, not in UTC")
    void todayFollowsBusinessZone() {
        // 23:30 UTC on 9 December is already 01:30 on 10 December in Athens.
        OverduePolicy justAfterAthensMidnight = policyAt(Instant.parse("2026-12-09T23:30:00Z"));

        assertThat(justAfterAthensMidnight.isOverdue(TODAY, TaskStatus.TODO)).isTrue();
    }

    private static OverduePolicy policyAt(Instant instant) {
        return new OverduePolicy(Clock.fixed(instant, ZoneOffset.UTC),
                new BusinessTimeProperties(ZoneId.of("Europe/Athens")));
    }
}
