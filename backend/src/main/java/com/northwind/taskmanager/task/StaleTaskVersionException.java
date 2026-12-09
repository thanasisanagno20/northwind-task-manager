package com.northwind.taskmanager.task;

/** The client edited an older version of the task than the one stored (ADR-009). */
// Mapped to HTTP 409 "concurrent-modification" by GlobalExceptionHandler.
public class StaleTaskVersionException extends RuntimeException {

    public StaleTaskVersionException(long taskId) {
        super("Task " + taskId + " was modified by someone else. Reload it and try again.");
    }
}
