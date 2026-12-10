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
@Table(name = "task_status_history")
public class StatusChange {

    // Auto-generated primary key.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The task this entry belongs to. updatable=false: an entry can never be moved to another task.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    private Task task;

    // Status before the change; null for the very first entry (the task was just created).
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 16, updatable = false)
    private TaskStatus fromStatus;

    // Status after the change.
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16, updatable = false)
    private TaskStatus toStatus;

    // Who made the change.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_id", nullable = false, updatable = false)
    private AppUser changedBy;

    // When the change happened.
    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected StatusChange() {
        // for JPA
    }

    // Private: instances are created only through the two named factories below.
    private StatusChange(Task task, TaskStatus fromStatus, TaskStatus toStatus, AppUser changedBy, Instant changedAt) {
        this.task = task;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    /** The first entry of every task: it came into existence in {@link Task#getStatus() its initial status}. */
    public static StatusChange creation(Task task, AppUser creator, Instant at) {
        // from = null, to = the task's current (initial) status.
        return new StatusChange(task, null, task.getStatus(), creator, at);
    }

    // A real change; call it AFTER the task's status was updated, because "to" is read from the task.
    public static StatusChange transition(Task task, TaskStatus from, AppUser changedBy, Instant at) {
        return new StatusChange(task, from, task.getStatus(), changedBy, at);
    }

    public Long getId() {
        return id;
    }

    public TaskStatus getFromStatus() {
        return fromStatus;
    }

    public TaskStatus getToStatus() {
        return toStatus;
    }

    public AppUser getChangedBy() {
        return changedBy;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
