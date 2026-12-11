package com.northwind.taskmanager.common.error;

/** One entry of the {@code errors} array of a validation problem; {@code field} matches the JSON property name. */
public record FieldViolation(String field, String message) {
}
