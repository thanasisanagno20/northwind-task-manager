// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

/** The client edited an older version of the task than the one stored (ADR-009). */
// Mapped to HTTP 409 "concurrent-modification" by GlobalExceptionHandler.
public class StaleTaskVersionException extends RuntimeException {

    // Method: stale task version exception.
    public StaleTaskVersionException(long taskId) {
        // Message shown to the client when its copy of the task is out of date.
        super("Task " + taskId + " was modified by someone else. Reload it and try again.");
    }
}
