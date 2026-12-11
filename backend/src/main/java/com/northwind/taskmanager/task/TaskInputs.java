// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

/**
 * Normalisation applied to task input before validation, so that length limits count what is actually stored and
 * "   " cannot slip through as a title or be stored as a description.
 */
// Utility class: only static methods, so it cannot be instantiated.
final class TaskInputs {

    // Method: task inputs.
    private TaskInputs() {
    }

    /** Titles are trimmed; a whitespace-only title becomes empty and fails {@code @NotBlank}. */
    static String normalizeTitle(String title) {
        // strip() removes leading/trailing whitespace (Unicode-aware, unlike the older trim()); null stays null.
        return title == null ? null : title.strip();
    }

    /** A blank description means "no description" and is stored as {@code null}; otherwise it is kept as typed. */
    static String normalizeDescription(String description) {
        // Gives back description == null || description.isBlank() ? null : descr....
        return description == null || description.isBlank() ? null : description;
    }
}
