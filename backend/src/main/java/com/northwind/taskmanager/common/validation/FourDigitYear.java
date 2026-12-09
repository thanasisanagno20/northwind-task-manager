package com.northwind.taskmanager.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The date's year must be between 1 and 9999. ISO-8601 parsing accepts expanded years such as {@code +10000-01-01},
 * which clients (and {@code YYYY-MM-DD} date pickers) cannot represent; {@code null} is left to {@code @NotNull}.
 */
@Documented
@Constraint(validatedBy = FourDigitYearValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface FourDigitYear {

    String message() default "must have a year between 1 and 9999";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
