// Package of this file: com.northwind.taskmanager.common.validation.
package com.northwind.taskmanager.common.validation;

// Bean Validation: the code that checks a custom rule.
import jakarta.validation.ConstraintValidator;
// Bean Validation: lets a validator customize its message.
import jakarta.validation.ConstraintValidatorContext;

// JDK: a calendar date without time or zone.
import java.time.LocalDate;

// The logic behind @FourDigitYear: it validates a LocalDate.
public class FourDigitYearValidator implements ConstraintValidator<FourDigitYear, LocalDate> {

    // Constant MIN_YEAR = 1.
    private static final int MIN_YEAR = 1;
    // Constant MAX_YEAR = 9999.
    private static final int MAX_YEAR = 9999;

    // Replaces a method of the parent type or interface.
    @Override
    public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
        // null is valid here on purpose: "required" is the job of @NotNull, so each rule has one responsibility.
        return value == null || (value.getYear() >= MIN_YEAR && value.getYear() <= MAX_YEAR);
    }
}
