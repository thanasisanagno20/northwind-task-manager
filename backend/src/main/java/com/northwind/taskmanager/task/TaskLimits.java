// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

/**
 * Text length limits, in Unicode code points. The single source for the request validators and the JPA column
 * lengths; the database columns (Flyway V1) and the frontend's {@code TASK_LIMITS} must match, which
 * {@code TextLimitsContractTest} verifies for the database.
 */
public final class TaskLimits {

    // Maximum characters of a task title.
    public static final int TITLE_MAX = 200;
    // Maximum characters of a task description.
    public static final int DESCRIPTION_MAX = 5000;
    // Maximum characters of a comment.
    public static final int COMMENT_MAX = 2000;

    // Method: task limits.
    private TaskLimits() {
    }
}
