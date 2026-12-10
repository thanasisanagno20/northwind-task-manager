// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class BusinessTimeProperties (package common.time).
import com.northwind.taskmanager.common.time.BusinessTimeProperties;
// Spring: generic managed bean.
import org.springframework.stereotype.Component;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;

/**
 * Decides whether a task is overdue. Computed by the backend so the UI and the API always agree (A-04).
 */
@Component
// Declares the class OverduePolicy.
public class OverduePolicy {

    // Injected so tests can freeze "now".
    private final Clock clock;
    // The time zone in which "today" is judged (Europe/Athens by default).
    private final ZoneId businessZone;

    // Method: overdue policy.
    public OverduePolicy(Clock clock, BusinessTimeProperties properties) {
        // Stores clock in the field clock.
        this.clock = clock;
        // Stores properties.timeZone() in the field businessZone.
        this.businessZone = properties.timeZone();
    }

    /**
     * A task is overdue when its due date is before today and it is not DONE (A-01). "Today" is taken in the business
     * zone, not UTC: just after midnight in Athens yesterday's tasks are already late although UTC is still on the
     * previous day. A task due today is not overdue.
     */
    public boolean isOverdue(LocalDate dueDate, TaskStatus status) {
        // Convert the current instant to a calendar date in the business time zone.
        LocalDate today = LocalDate.ofInstant(clock.instant(), businessZone);
        // Finished tasks are never overdue; otherwise a due date strictly before today means late.
        return status != TaskStatus.DONE && dueDate.isBefore(today);
    }
}
