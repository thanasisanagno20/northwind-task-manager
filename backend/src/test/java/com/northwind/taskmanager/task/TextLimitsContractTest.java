// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: the request types whose validators are inspected, the validation annotation, and test tools.
import com.northwind.taskmanager.comment.AddCommentRequest;
// Our own class MaxCodePoints (package common.validation).
import com.northwind.taskmanager.common.validation.MaxCodePoints;
// Our own class AbstractIntegrationTest (package support).
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The text limits exist in the Flyway schema, in the request validators and in the frontend ({@code TASK_LIMITS}).
 * This test pins the first two to each other, so changing one without the other fails the build.
 */
// A contract test: it fails if the database schema and the Java validators ever disagree about text length.
class TextLimitsContractTest extends AbstractIntegrationTest {

    // The test compares three places: DB column size, the shared constant, and the annotation on the request.
    @Test
    // Readable test name in reports: NFR-12: database column lengths equal the limits the request validators enforce
    @DisplayName("NFR-12: database column lengths equal the limits the request validators enforce")
    void columnLengthsMatchValidators() {
        // Title: the database column, the constant and both request validators must all be the same number.
        assertThat(columnLength("task", "title"))
                .isEqualTo(TaskLimits.TITLE_MAX)
                .isEqualTo(validatorLimit(CreateTaskRequest.class, "title"))
                .isEqualTo(validatorLimit(UpdateTaskRequest.class, "title"));
        // The same check for the description.
        assertThat(columnLength("task", "description"))
                .isEqualTo(TaskLimits.DESCRIPTION_MAX)
                .isEqualTo(validatorLimit(CreateTaskRequest.class, "description"))
                .isEqualTo(validatorLimit(UpdateTaskRequest.class, "description"));
        // And for comments.
        assertThat(columnLength("task_comment", "body"))
                .isEqualTo(TaskLimits.COMMENT_MAX)
                .isEqualTo(validatorLimit(AddCommentRequest.class, "body"));
    }

    // Asks PostgreSQL's catalogue for the declared maximum length of a column.
    private int columnLength(String table, String column) {
        // current_schema() (in the SQL below) = the schema Flyway created the tables in.
        Integer length = jdbc.queryForObject("""
                select character_maximum_length from information_schema.columns
                where table_schema = current_schema() and table_name = ? and column_name = ?""",
                Integer.class, table, column);
        // Fail with a clear message if the column does not exist or has no length limit.
        assertThat(length).as("%s.%s length", table, column).isNotNull();
        // Gives the value of length back to the caller.
        return length;
    }

    // Reads the number from the @MaxCodePoints annotation of a request field using reflection.
    private static int validatorLimit(Class<? extends Record> request, String component) {
        // Start of a block where an error is expected and handled.
        try {
            // (existing note kept)
            // On a record component the annotation lands on the private field (its declared @Target).
            MaxCodePoints limit = request.getDeclaredField(component).getAnnotation(MaxCodePoints.class);
            // Assertion: assertThat(limit).as("@MaxCodePoints on %s.%s", request.getSimpleName(), compon...
            assertThat(limit).as("@MaxCodePoints on %s.%s", request.getSimpleName(), component).isNotNull();
            // Gives back limit.value().
            return limit.value();
        // Handles that error here.
        } catch (NoSuchFieldException e) {
            // Stops with the error AssertionError("No component " + component + " on " + reque....
            throw new AssertionError("No component " + component + " on " + request.getSimpleName(), e);
        }
    }
}
