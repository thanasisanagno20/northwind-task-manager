// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: the mapper's collaborators and test tools (ReflectionTestUtils sets private fields).
import com.northwind.taskmanager.common.time.BusinessTimeProperties;
// Our own class Role (package security).
import com.northwind.taskmanager.security.Role;
// Our own class AppUser (package user).
import com.northwind.taskmanager.user.AppUser;
// Our own class UserRef (package user).
import com.northwind.taskmanager.user.UserRef;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring test: sets private fields in tests.
import org.springframework.test.util.ReflectionTestUtils;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;
// JDK: a fixed offset from UTC.
import java.time.ZoneOffset;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;

// Unit tests of TaskMapper: converting a Task entity into the JSON-facing summary and details records.
class TaskMapperTest {

    // Fixed time and two sample people.
    private static final Instant NOW = Instant.parse("2026-12-09T10:15:00Z");
    // Test user used as assignee or creator.
    private static final AppUser ALICE =
            new AppUser(UUID.fromString("a11ce000-0000-4000-8000-000000000001"), "alice", "Alice Anderson");
    // Test user used as assignee or creator.
    private static final AppUser BOB =
            new AppUser(UUID.fromString("b0b00000-0000-4000-8000-000000000002"), "bob", "Bob Brown");

    // The mapper under test with a fixed clock (so the overdue flag is predictable).
    private final TaskMapper mapper = new TaskMapper(new OverduePolicy(Clock.fixed(NOW, ZoneOffset.UTC),
            new BusinessTimeProperties(ZoneId.of("Europe/Athens"))));

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-13/FR-42: summary carries the list columns, overdue flag and the viewer's transitions
    @DisplayName("FR-13/FR-42: summary carries the list columns, overdue flag and the viewer's transitions")
    // An assignee viewing a TODO task past its due date: overdue=true, and only IN_PROGRESS is offered as a next step.
    void mapsSummary() {
        // Local value task: task(LocalDate.of(2026, 12, 8)).
        Task task = task(LocalDate.of(2026, 12, 8));

        // Local value summary: mapper.toSummary(task, Role.ASSIGNEE).
        TaskSummary summary = mapper.toSummary(task, Role.ASSIGNEE);

        // Assertion: assertThat(summary).isEqualTo(new TaskSummary(42, "Prepare deck", TaskStatus.TO...
        assertThat(summary).isEqualTo(new TaskSummary(42, "Prepare deck", TaskStatus.TODO, Priority.HIGH,
                LocalDate.of(2026, 12, 8), true, new UserRef(BOB.getId(), "bob", "Bob Brown"),
                new UserRef(ALICE.getId(), "alice", "Alice Anderson"), NOW, 0, List.of(TaskStatus.IN_PROGRESS)));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-31/FR-42: details add description, update time and version; transitions follow the role
    @DisplayName("FR-31/FR-42: details add description, update time and version; transitions follow the role")
    // An assigner viewing the task sees all moves from TODO, plus description, update time and version.
    void mapsDetails() {
        // Local value task: task(LocalDate.of(2026, 12, 20)).
        Task task = task(LocalDate.of(2026, 12, 20));

        // Local value details: mapper.toDetails(task, Role.ASSIGNER).
        TaskDetails details = mapper.toDetails(task, Role.ASSIGNER);

        // Checks that details.description() equals "Slides for Friday".
        assertThat(details.description()).isEqualTo("Slides for Friday");
        // Checks that details.updatedAt() equals NOW.
        assertThat(details.updatedAt()).isEqualTo(NOW);
        // Checks that details.version() is zero.
        assertThat(details.version()).isZero();
        // Checks that details.overdue() is false.
        assertThat(details.overdue()).isFalse();
        // Assertion: assertThat(details.allowedTransitions())
        assertThat(details.allowedTransitions())
                .containsExactly(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, TaskStatus.DONE);
    }

    // Helper: builds a task and forces its id to 42 (normally the database generates it).
    private static Task task(LocalDate dueDate) {
        // Local value task: Task.create("Prepare deck", "Slides for Friday", Priority.HIGH, dueDa....
        Task task = Task.create("Prepare deck", "Slides for Friday", Priority.HIGH, dueDate, BOB, ALICE, NOW);
        // Set the private id field, which only the database normally sets.
        ReflectionTestUtils.setField(task, "id", 42L);
        // Gives the value of task back to the caller.
        return task;
    }
}
