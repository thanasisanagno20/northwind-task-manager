// Package of this file: com.northwind.taskmanager.comment.
package com.northwind.taskmanager.comment;

// Our own class MaxCodePoints (package common.validation).
import com.northwind.taskmanager.common.validation.MaxCodePoints;
// Our own class TaskLimits (package task).
import com.northwind.taskmanager.task.TaskLimits;
// Bean Validation: text must not be empty or only spaces.
import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/tasks/{id}/comments}. The text is trimmed first, so the limits count what is stored. */
// Required, not only spaces, at most 2000 characters.
public record AddCommentRequest(@NotBlank @MaxCodePoints(TaskLimits.COMMENT_MAX) String body) {

    // Runs while the JSON is converted: trims the text (null stays null and is then rejected by @NotBlank).
    public AddCommentRequest {
        // Trim the comment text; null stays null so validation can reject it with a clear message.
        body = body == null ? null : body.strip();
    }
}
