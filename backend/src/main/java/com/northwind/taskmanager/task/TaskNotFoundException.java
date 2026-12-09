package com.northwind.taskmanager.task;

/**
 * The task does not exist or is not visible to the caller. Both cases share one exception so the response cannot
 * reveal whether a foreign task id exists (SEC-05).
 */
// Mapped to HTTP 404.
public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(long taskId) {
        super("Task " + taskId + " was not found.");
    }
}
