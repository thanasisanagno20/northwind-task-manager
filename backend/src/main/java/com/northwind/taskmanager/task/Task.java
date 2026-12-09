package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Role;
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
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A unit of work assigned to exactly one assignee (FR-43). State changes go through intention-revealing methods
 * rather than setters, so the rules (TODO on creation, server-set creator and timestamps) cannot be bypassed.
 */
@Entity
@Table(name = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = TaskLimits.TITLE_MAX)
    private String title;

    @Column(length = TaskLimits.DESCRIPTION_MAX)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskStatus status;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_id", nullable = false)
    private AppUser assignee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false, updatable = false)
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic lock (ADR-009): every update increments it and fails if another transaction got there first. */
    @Version
    private long version;

    protected Task() {
        // for JPA
    }

    /**
     * Creates a task in status TODO (FR-44) with creator and creation time supplied by the server, never by the
     * client (FR-21, SEC-06).
     */
    public static Task create(String title, String description, Priority priority, LocalDate dueDate,
                              AppUser assignee, AppUser createdBy, Instant now) {
        Task task = new Task();
        task.title = title;
        task.description = description;
        task.priority = priority;
        task.dueDate = dueDate;
        task.assignee = assignee;
        task.createdBy = createdBy;
        task.status = TaskStatus.TODO;
        task.createdAt = now;
        task.updatedAt = now;
        return task;
    }

    /**
     * Replaces every editable field, including the assignee (FR-22). Status is deliberately not editable here: it
     * follows the transition rules and is changed through {@code PATCH /status} only.
     */
    public void edit(String title, String description, Priority priority, LocalDate dueDate, AppUser assignee,
                     Instant now) {
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.dueDate = dueDate;
        this.assignee = assignee;
        this.updatedAt = now;
    }

    /**
     * Moves the task to {@code target} if the state machine allows it for {@code role} (ADR-006). Same-status
     * requests are refused too, so a blind retry after a lost response is reported instead of silently accepted.
     *
     * @throws InvalidStatusTransitionException naming the current status and the allowed targets
     */
    public void changeStatus(TaskStatus target, Role role, Instant now) {
        if (!TaskStatus.canTransition(status, target, role)) {
            throw new InvalidStatusTransitionException(status, target, TaskStatus.allowedTransitions(status, role));
        }
        this.status = target;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Priority getPriority() {
        return priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public AppUser getAssignee() {
        return assignee;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
