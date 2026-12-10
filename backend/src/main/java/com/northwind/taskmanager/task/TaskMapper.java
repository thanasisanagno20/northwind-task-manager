// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class Role (package security).
import com.northwind.taskmanager.security.Role;
// Our own class UserRef (package user).
import com.northwind.taskmanager.user.UserRef;
// Spring: generic managed bean.
import org.springframework.stereotype.Component;

/**
 * Turns task entities into response records. Lives in the service layer so entities never reach controllers, and
 * derives the computed fields (overdue, allowed transitions) in one place.
 */
@Component
// Declares the class TaskMapper.
class TaskMapper {

    // Decides the "overdue" flag.
    private final OverduePolicy overduePolicy;

    // Constructor of TaskMapper: Spring (or the caller) passes the dependencies in here.
    TaskMapper(OverduePolicy overduePolicy) {
        // Stores overduePolicy in the field overduePolicy.
        this.overduePolicy = overduePolicy;
    }

    // The short form used in lists (no description).
    TaskSummary toSummary(Task task, Role viewerRole) {
        // The argument order must match the record's component order in TaskSummary.
        return new TaskSummary(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                // Computed, never stored: it changes as time passes.
                overduePolicy.isOverdue(task.getDueDate(), task.getStatus()),
                UserRef.from(task.getAssignee()),
                UserRef.from(task.getCreatedBy()),
                task.getCreatedAt(),
                // The client sends this back when changing the status from the row (optimistic locking).
                task.getVersion(),
                // Only the transitions THIS viewer may perform, so the UI offers exactly what the API accepts.
                TaskStatus.allowedTransitions(task.getStatus(), viewerRole));
    }

    // The full form used for a single task (adds description and updatedAt).
    TaskDetails toDetails(Task task, Role viewerRole) {
        // Copy every field into the response, adding the overdue flag and the allowed transitions.
        return new TaskDetails(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                overduePolicy.isOverdue(task.getDueDate(), task.getStatus()),
                UserRef.from(task.getAssignee()),
                UserRef.from(task.getCreatedBy()),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getVersion(),
                TaskStatus.allowedTransitions(task.getStatus(), viewerRole));
    }
}
