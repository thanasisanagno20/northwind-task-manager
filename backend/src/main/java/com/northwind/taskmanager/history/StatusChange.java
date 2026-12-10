// Package of this file: com.northwind.taskmanager.history.
package com.northwind.taskmanager.history;

// Our own class Task (package task).
import com.northwind.taskmanager.task.Task;
// Our own class TaskStatus (package task).
import com.northwind.taskmanager.task.TaskStatus;
// Our own class AppUser (package user).
import com.northwind.taskmanager.user.AppUser;
// JPA mapping annotations (same meaning as in the Task entity).
import jakarta.persistence.Column;
// JPA: marks a class as a database table row.
import jakarta.persistence.Entity;
// JPA: how an enum is stored (we store the name as text).
import jakarta.persistence.EnumType;
// JPA: marks an enum field and its storage form.
import jakarta.persistence.Enumerated;
// JPA: lazy or eager loading of a relation.
import jakarta.persistence.FetchType;
// JPA: the database generates this value.
import jakarta.persistence.GeneratedValue;
// JPA: strategy used to generate the value.
import jakarta.persistence.GenerationType;
// JPA: marks the primary key field.
import jakarta.persistence.Id;
// JPA: the foreign key column of a relation.
import jakarta.persistence.JoinColumn;
// JPA: many rows of this entity point to one row of another.
import jakarta.persistence.ManyToOne;
// JPA: names the database table of an entity.
import jakarta.persistence.Table;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;

/**
 * One row of a task's status history (BON-03): who moved it from which status to which, and when. Creation is
 * recorded too, with {@code fromStatus = null}. Rows are immutable and are deleted only with their task.
 */
@Entity
// Names the database table: name = "task_status_history".
@Table(name = "task_status_history")
// Declares the class StatusChange.
public class StatusChange {

    // Auto-generated primary key.
    @Id
    // The database generates this value.
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // Field id of type Long.
    private Long id;

    // The task this entry belongs to. updatable=false: an entry can never be moved to another task.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // Foreign key column: name = "task_id", nullable = false, updatable = false.
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    // Field task of type Task.
    private Task task;

    // Status before the change; null for the very first entry (the task was just created).
    @Enumerated(EnumType.STRING)
    // Database column settings: name = "from_status", length = 16, updatable = false.
    @Column(name = "from_status", length = 16, updatable = false)
    // Field fromStatus of type TaskStatus.
    private TaskStatus fromStatus;

    // Status after the change.
    @Enumerated(EnumType.STRING)
    // Database column settings: name = "to_status", nullable = false, length = 16, updatable = false.
    @Column(name = "to_status", nullable = false, length = 16, updatable = false)
    // Field toStatus of type TaskStatus.
    private TaskStatus toStatus;

    // Who made the change.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // Foreign key column: name = "changed_by_id", nullable = false, updatable = false.
    @JoinColumn(name = "changed_by_id", nullable = false, updatable = false)
    // Field changedBy of type AppUser.
    private AppUser changedBy;

    // When the change happened.
    @Column(name = "changed_at", nullable = false, updatable = false)
    // Field changedAt of type Instant.
    private Instant changedAt;

    // Method: status change.
    protected StatusChange() {
        // for JPA
    }

    // Private: instances are created only through the two named factories below.
    private StatusChange(Task task, TaskStatus fromStatus, TaskStatus toStatus, AppUser changedBy, Instant changedAt) {
        // Stores task in the field task.
        this.task = task;
        // Stores fromStatus in the field fromStatus.
        this.fromStatus = fromStatus;
        // Stores toStatus in the field toStatus.
        this.toStatus = toStatus;
        // Stores changedBy in the field changedBy.
        this.changedBy = changedBy;
        // Stores changedAt in the field changedAt.
        this.changedAt = changedAt;
    }

    /** The first entry of every task: it came into existence in {@link Task#getStatus() its initial status}. */
    public static StatusChange creation(Task task, AppUser creator, Instant at) {
        // from = null, to = the task's current (initial) status.
        return new StatusChange(task, null, task.getStatus(), creator, at);
    }

    // A real change; call it AFTER the task's status was updated, because "to" is read from the task.
    public static StatusChange transition(Task task, TaskStatus from, AppUser changedBy, Instant at) {
        // Gives back new StatusChange(task, from, task.getStatus(), changedBy, a....
        return new StatusChange(task, from, task.getStatus(), changedBy, at);
    }

    // Getter: lets other classes read id.
    public Long getId() {
        // Gives the value of id back to the caller.
        return id;
    }

    // Getter: lets other classes read from status.
    public TaskStatus getFromStatus() {
        // Gives the value of fromStatus back to the caller.
        return fromStatus;
    }

    // Getter: lets other classes read to status.
    public TaskStatus getToStatus() {
        // Gives the value of toStatus back to the caller.
        return toStatus;
    }

    // Getter: lets other classes read changed by.
    public AppUser getChangedBy() {
        // Gives the value of changedBy back to the caller.
        return changedBy;
    }

    // Getter: lets other classes read changed at.
    public Instant getChangedAt() {
        // Gives the value of changedAt back to the caller.
        return changedAt;
    }
}
