package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Caller;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Query building blocks for tasks. Visibility is expressed once, here, and used both by the list and by single-task
 * lookups, so the two can never disagree about what an assignee may see (SEC-05, SEC-06).
 */
final class TaskSpecifications {

    private TaskSpecifications() {
    }

    /** Tasks the caller may see: all of them for an assigner, only their own for an assignee. */
    static Specification<Task> visibleTo(Caller caller) {
        return caller.isAssigner() ? Specification.allOf() : assignedTo(caller.id());
    }

    /**
     * Visible tasks narrowed by the filter. For an assignee the {@code assigneeId} filter is ignored rather than
     * rejected: the result is already scoped to the caller and a different id must not reveal anything.
     */
    static Specification<Task> visibleTo(Caller caller, TaskFilter filter) {
        List<Specification<Task>> conditions = new ArrayList<>();
        conditions.add(visibleTo(caller));
        if (caller.isAssigner() && filter.assigneeId() != null) {
            conditions.add(assignedTo(filter.assigneeId()));
        }
        if (filter.status() != null) {
            conditions.add(hasStatus(filter.status()));
        }
        return Specification.allOf(conditions);
    }

    static Specification<Task> hasId(long id) {
        return (task, query, criteria) -> criteria.equal(task.get("id"), id);
    }

    private static Specification<Task> assignedTo(UUID userId) {
        return (task, query, criteria) -> criteria.equal(task.get("assignee").get("id"), userId);
    }

    private static Specification<Task> hasStatus(TaskStatus status) {
        return (task, query, criteria) -> criteria.equal(task.get("status"), status);
    }
}
