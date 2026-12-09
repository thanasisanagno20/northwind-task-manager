package com.northwind.taskmanager;

// Imports: the service classes called directly, Spring Security test helpers and AssertJ.
import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.security.Role;
import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.task.CreateTaskRequest;
import com.northwind.taskmanager.task.Priority;
import com.northwind.taskmanager.task.TaskFilter;
import com.northwind.taskmanager.task.TaskService;
import com.northwind.taskmanager.user.AssigneeDirectory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The second authorization layer: services refuse forbidden roles even when called without the HTTP filter chain
 * (SEC-01, defence in depth per ADR-005).
 */
// Calls the services directly (no HTTP) to show that @PreAuthorize still blocks forbidden roles.
class MethodSecurityIntegrationTest extends AbstractIntegrationTest {

    // A caller with the assignee role.
    private static final Caller BOB = new Caller(TestUser.BOB.id(), "bob", "Bob Brown", Role.ASSIGNEE);

    @Autowired
    // Spring injects the real services.
    private TaskService taskService;

    @Autowired
    private AssigneeDirectory assigneeDirectory;

    @Test
    // Run the test as a signed-in user whose only role is ASSIGNEE.
    @WithMockUser(roles = "ASSIGNEE")
    @DisplayName("SEC-04: TaskService.create refuses an assignee")
    // An assignee may not create or delete tasks, even if the web layer were bypassed.
    void createRefusesAssignee() {
        CreateTaskRequest request = new CreateTaskRequest("Task", null, Priority.LOW, LocalDate.of(2026, 12, 20),
                TestUser.CAROL.id());

        assertThatThrownBy(() -> taskService.create(request, BOB)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> taskService.delete(1, BOB)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(roles = "ASSIGNEE")
    @DisplayName("SEC-04: AssigneeDirectory.assigneesFor refuses an assignee")
    // The assignee list is for assigners only.
    void assigneeListRefusesAssignee() {
        assertThatThrownBy(() -> assigneeDirectory.assigneesFor(BOB)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    // A user without any application role.
    @WithMockUser(roles = "SOMETHING_ELSE")
    @DisplayName("A-07: TaskService.list refuses a user without an application role")
    // Not even listing is allowed without a known role.
    void listRefusesUserWithoutRole() {
        assertThatThrownBy(() -> taskService.list(new TaskFilter(null, null), BOB))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(roles = "ASSIGNEE")
    @DisplayName("SEC-01: TaskService.list allows an assignee")
    // The positive control: an assignee may list (their own, here none) tasks.
    void listAllowsAssignee() {
        assertThat(taskService.list(new TaskFilter(null, null), BOB)).isEmpty();
    }
}
