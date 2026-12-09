package com.northwind.taskmanager.comment;

import com.northwind.taskmanager.task.Task;
import com.northwind.taskmanager.task.TaskLimits;
import com.northwind.taskmanager.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** A comment on a task (BON-04). Comments cannot be edited and are deleted only with their task. */
@Entity
@Table(name = "task_comment")
public class TaskComment {

    // Auto-generated primary key.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The task commented on (fixed once written).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    private Task task;

    // Who wrote it (fixed once written).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private AppUser author;

    // The text; updatable=false because comments cannot be edited.
    @Column(nullable = false, length = TaskLimits.COMMENT_MAX, updatable = false)
    private String body;

    // When it was written.
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TaskComment() {
        // for JPA
    }

    public TaskComment(Task task, AppUser author, String body, Instant createdAt) {
        this.task = task;
        this.author = author;
        this.body = body;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public AppUser getAuthor() {
        return author;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
