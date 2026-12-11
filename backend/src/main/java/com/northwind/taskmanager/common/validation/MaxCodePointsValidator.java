// Package of this file: com.northwind.taskmanager.common.validation.
package com.northwind.taskmanager.common.validation;

// Bean Validation: the code that checks a custom rule.
import jakarta.validation.ConstraintValidator;
// Bean Validation: lets a validator customize its message.
import jakarta.validation.ConstraintValidatorContext;

// The logic behind @MaxCodePoints: it works on any text type (String, StringBuilder, ...).
public class MaxCodePointsValidator implements ConstraintValidator<MaxCodePoints, CharSequence> {

    // The limit read from the annotation.
    private int max;

    // Called once when the validator is created; copies the limit from the annotation.
    @Override
    public void initialize(MaxCodePoints constraint) {
        // Stores constraint.value() in the field max.
        this.max = constraint.value();
    }

    // Replaces a method of the parent type or interface.
    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        // null is valid (required-ness is handled by other annotations). codePointCount counts real characters:
        // an emoji outside the basic plane is one code point although Java stores it as two chars.
        return value == null || Character.codePointCount(value, 0, value.length()) <= max;
    }
}
