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
 * The text may have at most {@link #value()} characters, counted as Unicode code points.
 *
 * <p>Used instead of {@code @Size}, which counts UTF-16 units and would treat an emoji as two characters. Code points
 * are what PostgreSQL's {@code char_length} and {@code varchar(n)} count and what the frontend counts, so all three
 * layers agree on the limit. {@code null} is valid; combine with {@code @NotNull} or {@code @NotBlank} if required.
 */
@Documented
// Names the class that performs the check.
@Constraint(validatedBy = MaxCodePointsValidator.class)
// May be placed on fields, methods and parameters.
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
// Kept at runtime so validation can read it.
@Retention(RetentionPolicy.RUNTIME)
// The annotation itself.
public @interface MaxCodePoints {

    // The maximum number of characters, written like @MaxCodePoints(200).
    int value();

    // {value} in the text is replaced by the number above.
    String message() default "must be at most {value} characters";

    // Required by Bean Validation, unused here.
    Class<?>[] groups() default {};

    // Required by Bean Validation, unused here.
    Class<? extends Payload>[] payload() default {};
}
