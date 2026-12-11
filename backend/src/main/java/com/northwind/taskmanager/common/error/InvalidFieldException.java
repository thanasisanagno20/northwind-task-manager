// Package of this file: com.northwind.taskmanager.common.error.
package com.northwind.taskmanager.common.error;

/**
 * A request field that is well-formed but violates a business rule only the service can check (for example an
 * assignee without the assignee role). Rendered exactly like a bean-validation error, so clients handle one shape.
 */
public class InvalidFieldException extends RuntimeException {

    // Name of the offending JSON property (for example "assigneeId").
    private final String field;

    // Method: invalid field exception.
    public InvalidFieldException(String field, String message) {
        // The message is shown to the client, so it must never contain sensitive details.
        super(message);
        // Stores field in the field field.
        this.field = field;
    }

    // Converts to the entry that goes into the response's "errors" list.
    public FieldViolation toViolation() {
        // Gives back new FieldViolation(field, getMessage()).
        return new FieldViolation(field, getMessage());
    }
}
