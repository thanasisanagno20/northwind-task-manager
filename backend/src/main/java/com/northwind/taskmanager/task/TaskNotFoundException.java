// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

/**
 * The task does not exist or is not visible to the caller. Both cases share one exception so the response cannot
 * reveal whether a foreign task id exists (SEC-05).
 */
// Mapped to HTTP 404.
public class TaskNotFoundException extends RuntimeException {

    // Method: task not found exception.
    public TaskNotFoundException(long taskId) {
        // Message used for both a missing task and one the caller may not see.
        super("Task " + taskId + " was not found.");
    }
}
