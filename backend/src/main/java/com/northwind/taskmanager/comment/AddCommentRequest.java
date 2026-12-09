package com.northwind.taskmanager.comment;

import com.northwind.taskmanager.common.validation.MaxCodePoints;
import com.northwind.taskmanager.task.TaskLimits;
import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/tasks/{id}/comments}. The text is trimmed first, so the limits count what is stored. */
// Required, not only spaces, at most 2000 characters.
public record AddCommentRequest(@NotBlank @MaxCodePoints(TaskLimits.COMMENT_MAX) String body) {

    // Runs while the JSON is converted: trims the text (null stays null and is then rejected by @NotBlank).
    public AddCommentRequest {
        body = body == null ? null : body.strip();
    }
}
