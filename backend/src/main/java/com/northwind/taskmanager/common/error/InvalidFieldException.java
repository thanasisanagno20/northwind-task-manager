package com.northwind.taskmanager.common.error;

/**
 * A request field that is well-formed but violates a business rule only the service can check (for example an
 * assignee without the assignee role). Rendered exactly like a bean-validation error, so clients handle one shape.
 */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public FieldViolation toViolation() {
        return new FieldViolation(field, getMessage());
    }
}
