package com.northwind.taskmanager.history;

import com.northwind.taskmanager.task.Task;
import com.northwind.taskmanager.task.TaskStatus;
import com.northwind.taskmanager.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One row of a task's status history (BON-03): who moved it from which status to which, and when. Creation is
 * recorded too, with {@code fromStatus = null}. Rows are immutable and are deleted only with their task.
 */
@Entity
@Table(name = "task_status_history")
public class StatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    private Task task;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 16, updatable = false)
    private TaskStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16, updatable = false)
    private TaskStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_id", nullable = false, updatable = false)
    private AppUser changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected StatusChange() {
        // for JPA
    }

    private StatusChange(Task task, TaskStatus fromStatus, TaskStatus toStatus, AppUser changedBy, Instant changedAt) {
        this.task = task;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    /** The first entry of every task: it came into existence in {@link Task#getStatus() its initial status}. */
    public static StatusChange creation(Task task, AppUser creator, Instant at) {
        return new StatusChange(task, null, task.getStatus(), creator, at);
    }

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
