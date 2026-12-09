package com.northwind.taskmanager.task;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class TaskRequestValidationTest {

    private static final UUID BOB = UUID.fromString("b0b00000-0000-4000-8000-000000000002");
    private static final LocalDate DUE = LocalDate.of(2026, 12, 20);

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    @DisplayName("NFR-12: a complete create request is valid")
    void validCreateRequest() {
        assertThat(violations(create("Prepare deck", "Slides", DUE))).isEmpty();
    }

    @Test
    @DisplayName("NFR-12: title, priority, due date and assignee are required (FR-43)")
    void requiredFields() {
        CreateTaskRequest request = new CreateTaskRequest(null, null, null, null, null);

        assertThat(violations(request)).containsOnlyKeys("title", "priority", "dueDate", "assigneeId");
    }

    @Test
    @DisplayName("NFR-12: the title is trimmed, so a whitespace-only title is blank")
    void whitespaceTitleIsBlank() {
        CreateTaskRequest request = create("   \t ", null, DUE);

        assertThat(request.title()).isEmpty();
        assertThat(violations(request)).containsExactly(entry("title", "must not be blank"));
    }

    @Test
    @DisplayName("NFR-12: the title limit of 200 characters is counted after trimming")
    void titleLengthCountedAfterTrim() {
        assertThat(violations(create("  " + "a".repeat(200) + "  ", null, DUE))).isEmpty();
        assertThat(violations(create("a".repeat(201), null, DUE))).containsOnlyKeys("title");
    }

    @Test
    @DisplayName("NFR-12: limits count characters (code points), so an emoji counts once, as in char_length")
    void lengthCountsCodePoints() {
        String emoji = "🚀";

        assertThat(violations(create(emoji.repeat(200), emoji.repeat(5000), DUE))).isEmpty();
        assertThat(violations(create(emoji.repeat(201), null, DUE)))
                .containsExactly(entry("title", "must be at most 200 characters"));
        assertThat(violations(create("Title", emoji.repeat(5001), DUE)))
                .containsExactly(entry("description", "must be at most 5000 characters"));
    }

    @Test
    @DisplayName("NFR-12: a blank description becomes null; the limit is 5000 characters")
    void descriptionRules() {
        assertThat(create("Title", "  \n ", DUE).description()).isNull();
        assertThat(violations(create("Title", "d".repeat(5000), DUE))).isEmpty();
        assertThat(violations(create("Title", "d".repeat(5001), DUE))).containsOnlyKeys("description");
    }

    @Test
    @DisplayName("NFR-12: due dates in year 9999 are accepted, later years rejected; past dates are allowed")
    void dueDateYearRange() {
        assertThat(violations(create("Title", null, LocalDate.of(9999, 12, 31)))).isEmpty();
        assertThat(violations(create("Title", null, LocalDate.of(2020, 1, 1)))).isEmpty();
        assertThat(violations(create("Title", null, LocalDate.of(10000, 1, 1))))
                .containsExactly(entry("dueDate", "must have a year between 1 and 9999"));
    }

    @Test
    @DisplayName("ADR-009: an update must carry the version the client edited")
    void updateRequiresVersion() {
        UpdateTaskRequest request = new UpdateTaskRequest(" Title ", "", Priority.LOW, DUE, BOB, null);

        assertThat(request.title()).isEqualTo("Title");
        assertThat(request.description()).isNull();
        assertThat(violations(request)).containsOnlyKeys("version");
    }

    private static CreateTaskRequest create(String title, String description, LocalDate dueDate) {
        return new CreateTaskRequest(title, description, Priority.HIGH, dueDate, BOB);
    }

    private static Map<String, String> violations(Object request) {
        return validator.validate(request).stream().collect(Collectors.toMap(
                violation -> violation.getPropertyPath().toString(), ConstraintViolation::getMessage));
    }
}
