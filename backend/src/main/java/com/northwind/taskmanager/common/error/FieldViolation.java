// Package of this file: com.northwind.taskmanager.common.error.
package com.northwind.taskmanager.common.error;

/** One entry of the {@code errors} array of a validation problem; {@code field} matches the JSON property name. */
// Example JSON: {"field": "title", "message": "must not be blank"}
public record FieldViolation(String field, String message) {
}
