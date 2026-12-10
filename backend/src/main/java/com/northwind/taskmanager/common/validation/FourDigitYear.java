// Package of this file: com.northwind.taskmanager.common.validation.
package com.northwind.taskmanager.common.validation;

// Bean Validation: marks an annotation as a validation rule.
import jakarta.validation.Constraint;
// Bean Validation: extra metadata slot required on custom rules.
import jakarta.validation.Payload;

// JDK: annotation shows up in the generated docs.
import java.lang.annotation.Documented;
// JDK: where an annotation may be placed.
import java.lang.annotation.ElementType;
// JDK: how long an annotation is kept.
import java.lang.annotation.Retention;
// JDK: the retention levels (runtime here).
import java.lang.annotation.RetentionPolicy;
// JDK: restricts where an annotation can be used.
import java.lang.annotation.Target;

/**
 * The date's year must be between 1 and 9999. ISO-8601 parsing accepts expanded years such as {@code +10000-01-01},
 * which clients (and {@code YYYY-MM-DD} date pickers) cannot represent; {@code null} is left to {@code @NotNull}.
 */
// Appears in the generated Javadoc.
@Documented
// Says which class implements the check.
@Constraint(validatedBy = FourDigitYearValidator.class)
// Where the annotation may be placed: fields, methods and parameters.
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
// Keep it at runtime so the validator can see it (by default annotations vanish after compilation).
@Retention(RetentionPolicy.RUNTIME)
// The annotation itself; put it on a LocalDate field.
public @interface FourDigitYear {

    // The error text when the check fails.
    String message() default "must have a year between 1 and 9999";

    // The next two are required by the Bean Validation standard; we do not use them.
    Class<?>[] groups() default {};

    // Required by Bean Validation, unused here.
    Class<? extends Payload>[] payload() default {};
}
