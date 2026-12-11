// Package of this file: com.northwind.taskmanager.
package com.northwind.taskmanager;

// Imports: the service classes called directly, Spring Security test helpers and AssertJ.
import com.northwind.taskmanager.security.Caller;
// Our own class Role (package security).
import com.northwind.taskmanager.security.Role;
// Our own class AbstractIntegrationTest (package support).
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// Our own class CreateTaskRequest (package task).
import com.northwind.taskmanager.task.CreateTaskRequest;
// Our own class Priority (package task).
import com.northwind.taskmanager.task.Priority;
// Our own class TaskFilter (package task).
import com.northwind.taskmanager.task.TaskFilter;
// Our own class TaskService (package task).
import com.northwind.taskmanager.task.TaskService;
// Our own class AssigneeDirectory (package user).
import com.northwind.taskmanager.user.AssigneeDirectory;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: inject a bean here.
import org.springframework.beans.factory.annotation.Autowired;
// Spring Security: caller is authenticated but not allowed (403).
import org.springframework.security.access.AccessDeniedException;
// Spring Security test: pretend a user is logged in.
import org.springframework.security.test.context.support.WithMockUser;

// JDK: a calendar date without time or zone.
import java.time.LocalDate;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The second authorization layer: services refuse forbidden roles even when called without the HTTP filter chain
 * (SEC-01, defence in depth per ADR-005).
 */
// Calls the services directly (no HTTP) to show that @PreAuthorize still blocks forbidden roles.
class MethodSecurityIntegrationTest extends AbstractIntegrationTest {

    // A caller with the assignee role.
    private static final Caller BOB = new Caller(TestUser.BOB.id(), "bob", "Bob Brown", Role.ASSIGNEE);

    // Spring injects the matching bean here.
    @Autowired
    // Spring injects the real services.
    private TaskService taskService;

    // Spring injects the matching bean here.
    @Autowired
    // Field assigneeDirectory of type AssigneeDirectory.
    private AssigneeDirectory assigneeDirectory;

    // Marks the next method as a test that JUnit runs.
    @Test
    // Run the test as a signed-in user whose only role is ASSIGNEE.
    @WithMockUser(roles = "ASSIGNEE")
    // Readable test name in reports: SEC-04: TaskService.create refuses an assignee
    @DisplayName("SEC-04: TaskService.create refuses an assignee")
    // An assignee may not create or delete tasks, even if the web layer were bypassed.
    void createRefusesAssignee() {
        // A valid create request for the test.
        CreateTaskRequest request = new CreateTaskRequest("Task", null, Priority.LOW, LocalDate.of(2026, 12, 20),
                TestUser.CAROL.id());

        // Assertion: assertThatThrownBy(() -> taskService.create(request, BOB)).isInstanceOf(AccessD...
        assertThatThrownBy(() -> taskService.create(request, BOB)).isInstanceOf(AccessDeniedException.class);
        // Assertion: assertThatThrownBy(() -> taskService.delete(1, BOB)).isInstanceOf(AccessDeniedE...
        assertThatThrownBy(() -> taskService.delete(1, BOB)).isInstanceOf(AccessDeniedException.class);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Run the test as a fake logged-in user with this role.
    @WithMockUser(roles = "ASSIGNEE")
    // Readable test name in reports: SEC-04: AssigneeDirectory.assigneesFor refuses an assignee
    @DisplayName("SEC-04: AssigneeDirectory.assigneesFor refuses an assignee")
    // The assignee list is for assigners only.
    void assigneeListRefusesAssignee() {
        // Assertion: assertThatThrownBy(() -> assigneeDirectory.assigneesFor(BOB)).isInstanceOf(Acce...
        assertThatThrownBy(() -> assigneeDirectory.assigneesFor(BOB)).isInstanceOf(AccessDeniedException.class);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // A user without any application role.
    @WithMockUser(roles = "SOMETHING_ELSE")
    // Readable test name in reports: A-07: TaskService.list refuses a user without an application role
    @DisplayName("A-07: TaskService.list refuses a user without an application role")
    // Not even listing is allowed without a known role.
    void listRefusesUserWithoutRole() {
        // Assertion: assertThatThrownBy(() -> taskService.list(new TaskFilter(null, null), BOB))
        assertThatThrownBy(() -> taskService.list(new TaskFilter(null, null), BOB))
                .isInstanceOf(AccessDeniedException.class);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Run the test as a fake logged-in user with this role.
    @WithMockUser(roles = "ASSIGNEE")
    // Readable test name in reports: SEC-01: TaskService.list allows an assignee
    @DisplayName("SEC-01: TaskService.list allows an assignee")
    // The positive control: an assignee may list (their own, here none) tasks.
    void listAllowsAssignee() {
        // Checks that taskService.list(new TaskFilter(null, n... is empty.
        assertThat(taskService.list(new TaskFilter(null, null), BOB)).isEmpty();
    }
}
