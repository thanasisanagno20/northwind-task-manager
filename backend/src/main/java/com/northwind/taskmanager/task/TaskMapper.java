package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Role;
import com.northwind.taskmanager.user.UserRef;
import org.springframework.stereotype.Component;

/**
 * Turns task entities into response records. Lives in the service layer so entities never reach controllers, and
 * derives the computed fields (overdue, allowed transitions) in one place.
 */
@Component
class TaskMapper {

    private final OverduePolicy overduePolicy;

    TaskMapper(OverduePolicy overduePolicy) {
        this.overduePolicy = overduePolicy;
    }

    TaskSummary toSummary(Task task, Role viewerRole) {
        return new TaskSummary(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                overduePolicy.isOverdue(task.getDueDate(), task.getStatus()),
                UserRef.from(task.getAssignee()),
                UserRef.from(task.getCreatedBy()),
                task.getCreatedAt(),
                task.getVersion(),
                TaskStatus.allowedTransitions(task.getStatus(), viewerRole));
    }

    TaskDetails toDetails(Task task, Role viewerRole) {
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
