// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: the Bean Validation API (the same library Spring uses for request checking), JUnit and AssertJ.
import jakarta.validation.ConstraintViolation;
// Bean Validation: entry point to build a validator.
import jakarta.validation.Validation;
// Bean Validation: runs the rules on an object.
import jakarta.validation.Validator;
// Bean Validation: creates validators.
import jakarta.validation.ValidatorFactory;
// JUnit: runs once after all tests of the class.
import org.junit.jupiter.api.AfterAll;
// JUnit: runs once before all tests of the class.
import org.junit.jupiter.api.BeforeAll;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;

// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: key to value collection.
import java.util.Map;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;
// JDK: ways to collect a stream into a result.
import java.util.stream.Collectors;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: a key-value pair for map assertions.
import static org.assertj.core.api.Assertions.entry;

// Unit tests of the validation rules on the request records, run without starting Spring.
class TaskRequestValidationTest {

    // Sample assignee id and due date used in many tests.
    private static final UUID BOB = UUID.fromString("b0b00000-0000-4000-8000-000000000002");
    // Constant DUE = LocalDate.of(2026, 12, 20).
    private static final LocalDate DUE = LocalDate.of(2026, 12, 20);

    // The validator is built once for the whole class (it is expensive) and closed afterwards.
    private static ValidatorFactory validatorFactory;
    // Field validator of type Validator.
    private static Validator validator;

    // Runs once before all tests.
    @BeforeAll
    static void createValidator() {
        // Set up or close the Bean Validation validator.
        validatorFactory = Validation.buildDefaultValidatorFactory();
        // Set up or close the Bean Validation validator.
        validator = validatorFactory.getValidator();
    }

    // Runs once after all tests: release the validator resources.
    @AfterAll
    static void closeValidator() {
        // Set up or close the Bean Validation validator.
        validatorFactory.close();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: a complete create request is valid
    @DisplayName("NFR-12: a complete create request is valid")
    // A normal request has no violations.
    void validCreateRequest() {
        // Checks that violations(create("Prepare deck", "Slid... is empty.
        assertThat(violations(create("Prepare deck", "Slides", DUE))).isEmpty();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: title, priority, due date and assignee are required (FR-43)
    @DisplayName("NFR-12: title, priority, due date and assignee are required (FR-43)")
    // An all-null request violates exactly the four required fields (description is optional).
    void requiredFields() {
        // Local value request: new CreateTaskRequest(null, null, null, null, null).
        CreateTaskRequest request = new CreateTaskRequest(null, null, null, null, null);

        // Assertion: assertThat(violations(request)).containsOnlyKeys("title", "priority", "dueDate"...
        assertThat(violations(request)).containsOnlyKeys("title", "priority", "dueDate", "assigneeId");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: the title is trimmed, so a whitespace-only title is blank
    @DisplayName("NFR-12: the title is trimmed, so a whitespace-only title is blank")
    // The record trims the title when built, so spaces and tabs become an empty string, which is rejected.
    void whitespaceTitleIsBlank() {
        // Local value request: create(" \t ", null, DUE).
        CreateTaskRequest request = create("   \t ", null, DUE);

        // Checks that request.title() is empty.
        assertThat(request.title()).isEmpty();
        // Checks that violations(request) is exactly entry("title", "must not be blank").
        assertThat(violations(request)).containsExactly(entry("title", "must not be blank"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: the title limit of 200 characters is counted after trimming
    @DisplayName("NFR-12: the title limit of 200 characters is counted after trimming")
    // 200 characters plus surrounding spaces is fine; 201 is too long.
    void titleLengthCountedAfterTrim() {
        // Checks that violations(create(" " + "a".repeat(200)... is empty.
        assertThat(violations(create("  " + "a".repeat(200) + "  ", null, DUE))).isEmpty();
        // Assertion: assertThat(violations(create("a".repeat(201), null, DUE))).containsOnlyKeys("ti...
        assertThat(violations(create("a".repeat(201), null, DUE))).containsOnlyKeys("title");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: limits count characters (code points), so an emoji counts once, as in char_length
    @DisplayName("NFR-12: limits count characters (code points), so an emoji counts once, as in char_length")
    // Emoji count as ONE character (as PostgreSQL's char_length does), so 200 emoji are allowed and 201 are not.
    void lengthCountsCodePoints() {
        // Local value emoji: "🚀".
        String emoji = "🚀";

        // Checks that violations(create(emoji.repeat(200), em... is empty.
        assertThat(violations(create(emoji.repeat(200), emoji.repeat(5000), DUE))).isEmpty();
        // Assertion: assertThat(violations(create(emoji.repeat(201), null, DUE)))
        assertThat(violations(create(emoji.repeat(201), null, DUE)))
                .containsExactly(entry("title", "must be at most 200 characters"));
        // Assertion: assertThat(violations(create("Title", emoji.repeat(5001), DUE)))
        assertThat(violations(create("Title", emoji.repeat(5001), DUE)))
                .containsExactly(entry("description", "must be at most 5000 characters"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: a blank description becomes null; the limit is 5000 characters
    @DisplayName("NFR-12: a blank description becomes null; the limit is 5000 characters")
    // A blank description becomes null; 5000 characters pass, 5001 fail.
    void descriptionRules() {
        // Assertion: assertThat(create("Title", " \n ", DUE).description()).isNull()
        assertThat(create("Title", "  \n ", DUE).description()).isNull();
        // Checks that violations(create("Title", "d".repeat(5... is empty.
        assertThat(violations(create("Title", "d".repeat(5000), DUE))).isEmpty();
        // Assertion: assertThat(violations(create("Title", "d".repeat(5001), DUE))).containsOnlyKeys...
        assertThat(violations(create("Title", "d".repeat(5001), DUE))).containsOnlyKeys("description");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: due dates in year 9999 are accepted, later years rejected; past dates are allowed
    @DisplayName("NFR-12: due dates in year 9999 are accepted, later years rejected; past dates are allowed")
    // Any year up to 9999 is accepted (including past dates); year 10000 is rejected.
    void dueDateYearRange() {
        // Checks that violations(create("Title", null, LocalD... is empty.
        assertThat(violations(create("Title", null, LocalDate.of(9999, 12, 31)))).isEmpty();
        // Checks that violations(create("Title", null, LocalD... is empty.
        assertThat(violations(create("Title", null, LocalDate.of(2020, 1, 1)))).isEmpty();
        // Assertion: assertThat(violations(create("Title", null, LocalDate.of(10000, 1, 1))))
        assertThat(violations(create("Title", null, LocalDate.of(10000, 1, 1))))
                .containsExactly(entry("dueDate", "must have a year between 1 and 9999"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-009: an update must carry the version the client edited
    @DisplayName("ADR-009: an update must carry the version the client edited")
    // An update without a version is invalid: the client must say which version it edited (optimistic locking).
    void updateRequiresVersion() {
        // Local value request: new UpdateTaskRequest(" Title ", "", Priority.LOW, DUE, BOB, null).
        UpdateTaskRequest request = new UpdateTaskRequest(" Title ", "", Priority.LOW, DUE, BOB, null);

        // Checks that request.title() equals "Title".
        assertThat(request.title()).isEqualTo("Title");
        // Checks that request.description() is null.
        assertThat(request.description()).isNull();
        // Assertion: assertThat(violations(request)).containsOnlyKeys("version")
        assertThat(violations(request)).containsOnlyKeys("version");
    }

    // Helper: builds a create request with HIGH priority and Bob as assignee.
    private static CreateTaskRequest create(String title, String description, LocalDate dueDate) {
        // Gives back new CreateTaskRequest(title, description, Priority.HIGH, du....
        return new CreateTaskRequest(title, description, Priority.HIGH, dueDate, BOB);
    }

    // Helper: runs the validator and returns "field -> message" for each violation.
    private static Map<String, String> violations(Object request) {
        // Validate the request and collect field to message.
        return validator.validate(request).stream().collect(Collectors.toMap(
                violation -> violation.getPropertyPath().toString(), ConstraintViolation::getMessage));
    }
}
