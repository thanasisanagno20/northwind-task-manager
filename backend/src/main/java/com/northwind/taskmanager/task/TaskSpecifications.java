// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Spring Data JPA: building block for dynamic queries.
import org.springframework.data.jpa.domain.Specification;

// JDK: growable list.
import java.util.ArrayList;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Query building blocks for tasks. Visibility is expressed once, here, and used both by the list and by single-task
 * lookups, so the two can never disagree about what an assignee may see (SEC-05, SEC-06).
 */
// final + private constructor: a pure utility class that nobody can instantiate or extend.
final class TaskSpecifications {

    // Method: task specifications.
    private TaskSpecifications() {
    }

    /** Tasks the caller may see: all of them for an assigner, only their own for an assignee. */
    static Specification<Task> visibleTo(Caller caller) {
        // allOf() with no conditions means "no restriction" (all rows).
        return caller.isAssigner() ? Specification.allOf() : assignedTo(caller.id());
    }

    /**
     * Visible tasks narrowed by the filter. For an assignee the {@code assigneeId} filter is ignored rather than
     * rejected: the result is already scoped to the caller and a different id must not reveal anything.
     */
    static Specification<Task> visibleTo(Caller caller, TaskFilter filter) {
        // Local value conditions: new ArrayList<>().
        List<Specification<Task>> conditions = new ArrayList<>();
        // The visibility rule is always the first condition and can never be removed by a filter.
        conditions.add(visibleTo(caller));
        // Only an assigner may filter by another person.
        if (caller.isAssigner() && filter.assigneeId() != null) {
            // Add the assignee condition when the filter has one.
            conditions.add(assignedTo(filter.assigneeId()));
        }
        // Optional status filter.
        if (filter.status() != null) {
            // Add the status condition when the filter has one.
            conditions.add(hasStatus(filter.status()));
        }
        // Combine with AND.
        return Specification.allOf(conditions);
    }

    // WHERE id = ?
    static Specification<Task> hasId(long id) {
        // The lambda receives the table (task), the query and a builder for conditions (criteria).
        return (task, query, criteria) -> criteria.equal(task.get("id"), id);
    }

    // WHERE assignee_id = ?
    private static Specification<Task> assignedTo(UUID userId) {
        // Gives back (task, query, criteria) -> criteria.equal(task.get("assigne....
        return (task, query, criteria) -> criteria.equal(task.get("assignee").get("id"), userId);
    }

    // WHERE status = ?
    private static Specification<Task> hasStatus(TaskStatus status) {
        // Gives back (task, query, criteria) -> criteria.equal(task.get("status"....
        return (task, query, criteria) -> criteria.equal(task.get("status"), status);
    }
}
