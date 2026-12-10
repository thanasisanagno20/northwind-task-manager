package com.northwind.taskmanager.comment;

// Our own class Task (package task).
import com.northwind.taskmanager.task.Task;
// Our own class TaskLimits (package task).
import com.northwind.taskmanager.task.TaskLimits;
// Our own class AppUser (package user).
import com.northwind.taskmanager.user.AppUser;
// JPA: configures a database column of an entity field.
import jakarta.persistence.Column;
// JPA: marks a class as a database table row.
import jakarta.persistence.Entity;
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
