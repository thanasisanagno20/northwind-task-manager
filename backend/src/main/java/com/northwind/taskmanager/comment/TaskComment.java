// Package of this file: com.northwind.taskmanager.comment.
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
// Names the database table: name = "task_comment".
@Table(name = "task_comment")
// Declares the class TaskComment.
public class TaskComment {

    // Auto-generated primary key.
    @Id
    // The database generates this value.
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // Field id of type Long.
    private Long id;

    // The task commented on (fixed once written).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // Foreign key column: name = "task_id", nullable = false, updatable = false.
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    // Field task of type Task.
    private Task task;

    // Who wrote it (fixed once written).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // Foreign key column: name = "author_id", nullable = false, updatable = false.
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    // Field author of type AppUser.
    private AppUser author;

    // The text; updatable=false because comments cannot be edited.
    @Column(nullable = false, length = TaskLimits.COMMENT_MAX, updatable = false)
    // Field body of type String.
    private String body;

    // When it was written.
    @Column(name = "created_at", nullable = false, updatable = false)
    // Field createdAt of type Instant.
    private Instant createdAt;

    // Method: task comment.
    protected TaskComment() {
        // for JPA
    }

    public TaskComment(Task task, AppUser author, String body, Instant createdAt) {
        // Stores task in the field task.
        this.task = task;
        // Stores author in the field author.
        this.author = author;
        // Stores body in the field body.
        this.body = body;
        // Stores createdAt in the field createdAt.
        this.createdAt = createdAt;
    }

    // Getter: lets other classes read id.
    public Long getId() {
        // Gives the value of id back to the caller.
        return id;
    }

    // Getter: lets other classes read author.
    public AppUser getAuthor() {
        // Gives the value of author back to the caller.
        return author;
    }

    // Getter: lets other classes read body.
    public String getBody() {
        // Gives the value of body back to the caller.
        return body;
    }

    // Getter: lets other classes read created at.
    public Instant getCreatedAt() {
        // Gives the value of createdAt back to the caller.
        return createdAt;
    }
}
