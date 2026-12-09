package com.northwind.taskmanager.comment;

import com.northwind.taskmanager.user.UserRef;

import java.time.Instant;

/** A comment as returned by the comments endpoints. */
public record Comment(long id, UserRef author, String body, Instant createdAt) {

    static Comment from(TaskComment comment) {
        return new Comment(comment.getId(), UserRef.from(comment.getAuthor()), comment.getBody(),
                comment.getCreatedAt());
    }
}
