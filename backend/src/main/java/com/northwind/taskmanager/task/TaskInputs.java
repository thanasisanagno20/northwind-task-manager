package com.northwind.taskmanager.task;

/**
 * Normalisation applied to task input before validation, so that length limits count what is actually stored and
 * "   " cannot slip through as a title or be stored as a description.
 */
final class TaskInputs {

    private TaskInputs() {
    }

    /** Titles are trimmed; a whitespace-only title becomes empty and fails {@code @NotBlank}. */
    static String normalizeTitle(String title) {
        return title == null ? null : title.strip();
    }

    /** A blank description means "no description" and is stored as {@code null}; otherwise it is kept as typed. */
    static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description;
    }
}
