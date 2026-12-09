package com.northwind.taskmanager.task;

import com.northwind.taskmanager.comment.AddCommentRequest;
import com.northwind.taskmanager.common.validation.MaxCodePoints;
import com.northwind.taskmanager.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The text limits exist in the Flyway schema, in the request validators and in the frontend ({@code TASK_LIMITS}).
 * This test pins the first two to each other, so changing one without the other fails the build.
 */
class TextLimitsContractTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("NFR-12: database column lengths equal the limits the request validators enforce")
    void columnLengthsMatchValidators() {
        assertThat(columnLength("task", "title"))
                .isEqualTo(TaskLimits.TITLE_MAX)
                .isEqualTo(validatorLimit(CreateTaskRequest.class, "title"))
                .isEqualTo(validatorLimit(UpdateTaskRequest.class, "title"));
        assertThat(columnLength("task", "description"))
                .isEqualTo(TaskLimits.DESCRIPTION_MAX)
                .isEqualTo(validatorLimit(CreateTaskRequest.class, "description"))
                .isEqualTo(validatorLimit(UpdateTaskRequest.class, "description"));
        assertThat(columnLength("task_comment", "body"))
                .isEqualTo(TaskLimits.COMMENT_MAX)
                .isEqualTo(validatorLimit(AddCommentRequest.class, "body"));
    }

    private int columnLength(String table, String column) {
        Integer length = jdbc.queryForObject("""
                select character_maximum_length from information_schema.columns
                where table_schema = current_schema() and table_name = ? and column_name = ?""",
                Integer.class, table, column);
        assertThat(length).as("%s.%s length", table, column).isNotNull();
        return length;
    }

    private static int validatorLimit(Class<? extends Record> request, String component) {
        try {
            // On a record component the annotation lands on the private field (its declared @Target).
            MaxCodePoints limit = request.getDeclaredField(component).getAnnotation(MaxCodePoints.class);
            assertThat(limit).as("@MaxCodePoints on %s.%s", request.getSimpleName(), component).isNotNull();
            return limit.value();
        } catch (NoSuchFieldException e) {
            throw new AssertionError("No component " + component + " on " + request.getSimpleName(), e);
        }
    }
}
