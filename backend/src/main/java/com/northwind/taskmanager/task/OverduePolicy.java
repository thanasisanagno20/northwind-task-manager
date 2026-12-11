package com.northwind.taskmanager.task;

import com.northwind.taskmanager.common.time.BusinessTimeProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Decides whether a task is overdue. Computed by the backend so the UI and the API always agree (A-04).
 */
@Component
public class OverduePolicy {

    private final Clock clock;
    private final ZoneId businessZone;

    public OverduePolicy(Clock clock, BusinessTimeProperties properties) {
        this.clock = clock;
        this.businessZone = properties.timeZone();
    }

    /**
     * A task is overdue when its due date is before today and it is not DONE (A-01). "Today" is taken in the business
     * zone, not UTC: just after midnight in Athens yesterday's tasks are already late although UTC is still on the
     * previous day. A task due today is not overdue.
     */
    public boolean isOverdue(LocalDate dueDate, TaskStatus status) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), businessZone);
        return status != TaskStatus.DONE && dueDate.isBefore(today);
    }
}
