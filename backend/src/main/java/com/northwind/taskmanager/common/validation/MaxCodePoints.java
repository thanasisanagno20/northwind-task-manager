package com.northwind.taskmanager.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The text may have at most {@link #value()} characters, counted as Unicode code points.
 *
 * <p>Used instead of {@code @Size}, which counts UTF-16 units and would treat an emoji as two characters. Code points
 * are what PostgreSQL's {@code char_length} and {@code varchar(n)} count and what the frontend counts, so all three
 * layers agree on the limit. {@code null} is valid; combine with {@code @NotNull} or {@code @NotBlank} if required.
 */
@Documented
@Constraint(validatedBy = MaxCodePointsValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxCodePoints {

    // The maximum number of characters, written like @MaxCodePoints(200).
    int value();

    // {value} in the text is replaced by the number above.
    String message() default "must be at most {value} characters";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
