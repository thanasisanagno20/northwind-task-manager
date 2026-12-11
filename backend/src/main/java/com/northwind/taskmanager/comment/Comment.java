// Package of this file: com.northwind.taskmanager.comment.
package com.northwind.taskmanager.comment;

// Our own class UserRef (package user).
import com.northwind.taskmanager.user.UserRef;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;

/** A comment as returned by the comments endpoints. */
public record Comment(long id, UserRef author, String body, Instant createdAt) {

    // Entity -> response object.
    static Comment from(TaskComment comment) {
        // Build the response object from the stored comment, hiding the entity details from the API.
        return new Comment(comment.getId(), UserRef.from(comment.getAuthor()), comment.getBody(),
                comment.getCreatedAt());
    }
}
