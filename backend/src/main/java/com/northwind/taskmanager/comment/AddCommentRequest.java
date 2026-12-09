package com.northwind.taskmanager.comment;

import com.northwind.taskmanager.common.validation.MaxCodePoints;
import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/tasks/{id}/comments}. The text is trimmed first, so the limits count what is stored. */
public record AddCommentRequest(@NotBlank @MaxCodePoints(2000) String body) {

    public AddCommentRequest {
        body = body == null ? null : body.strip();
    }
}
