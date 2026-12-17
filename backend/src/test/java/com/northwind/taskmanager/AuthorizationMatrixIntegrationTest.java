// Package of this file: com.northwind.taskmanager.
package com.northwind.taskmanager;

// Imports: test base, demo users, JUnit parameterized tests and MockMvc helpers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// Our own class TaskStatus (package task).
import com.northwind.taskmanager.task.TaskStatus;
// JUnit: runs before every test.
import org.junit.jupiter.api.BeforeEach;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: groups tests in an inner class.
import org.junit.jupiter.api.Nested;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// JUnit: runs the same test with several inputs.
import org.junit.jupiter.params.ParameterizedTest;
// JUnit: one row of inputs for a parameterized test.
import org.junit.jupiter.params.provider.Arguments;
// JUnit: inputs produced by a method.
import org.junit.jupiter.params.provider.MethodSource;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// Spring test: builds a fake request.
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// JDK: growable list.
import java.util.ArrayList;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;
// JDK: pipeline of element operations.
import java.util.stream.Stream;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// MockMvc: builds a DELETE request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: builds a PATCH request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// MockMvc: builds a PUT request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The authorization table of architecture.md §6, executed row by row: role × endpoint × ownership (SEC-01, SEC-04,
 * SEC-05, EV-04). Each case starts from the same two tasks: one assigned to Bob (the assignee acting here, "own")
 * and one assigned to Carol ("foreign"); "missing" is an id that does not exist.
 */
// One big table test: every actor x endpoint x ownership combination with the expected HTTP status.
class AuthorizationMatrixIntegrationTest extends AbstractIntegrationTest {

    // An id that surely does not exist.
    private static final long MISSING_ID = 999_999;

    // The two fixture tasks: Bob's and Carol's.
    private long bobsTask;
    // Field carolsTask of type long.
    private long carolsTask;

    // Before each case: insert the two tasks.
    @BeforeEach
    void createTasks() {
        // Insert the task and remember its id.
        bobsTask = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        // Insert the task and remember its id.
        carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);
    }

    // Runs once for each row produced by matrix() below; the name shows actor, endpoint, ownership and status.
    @ParameterizedTest(name = "{0} {1} {2} -> {3}")
    // Input rows for the parameterized test above/below: "matrix"
    @MethodSource("matrix")
    // Readable test name in reports: SEC-01/SEC-04/SEC-05: authorization matrix
    @DisplayName("SEC-01/SEC-04/SEC-05: authorization matrix")
    // Build the request for the endpoint, add the actor's token (or none), send it and check the status code.
    void authorizationMatrix(Actor actor, Endpoint endpoint, Ownership ownership, int expectedStatus)
            throws Exception {
        // Local value target: target(ownership).
        TargetTask target = target(ownership);
        // Builds a VALID request for the endpoint (so only authorization can change the status code).
        MockHttpServletRequestBuilder request = endpoint.request(target.id(), target.assignee());

        // Send the request and check the HTTP status.
        mockMvc.perform(actor.authenticate(request)).andExpect(status().is(expectedStatus));
    }

    // The table itself. Each row: who, which endpoint, whose task, expected status.
    static Stream<Arguments> matrix() {
        // Local value rows: new ArrayList<>().
        List<Arguments> rows = new ArrayList<>();
        // Collection endpoints: ownership does not apply.
        // Endpoints that are not about one task: everybody may call /api/me and list tasks; only assigners may list assignees or create.
        rows.add(Arguments.of(Actor.ASSIGNER, Endpoint.ME, Ownership.NONE, 200));
        // Row: assignee calling me (none) must get HTTP 200.
        rows.add(Arguments.of(Actor.ASSIGNEE, Endpoint.ME, Ownership.NONE, 200));
        // Row: assigner calling list assignees (none) must get HTTP 200.
        rows.add(Arguments.of(Actor.ASSIGNER, Endpoint.LIST_ASSIGNEES, Ownership.NONE, 200));
        // Row: assignee calling list assignees (none) must get HTTP 403.
        rows.add(Arguments.of(Actor.ASSIGNEE, Endpoint.LIST_ASSIGNEES, Ownership.NONE, 403));
        // Row: assigner calling list tasks (none) must get HTTP 200.
        rows.add(Arguments.of(Actor.ASSIGNER, Endpoint.LIST_TASKS, Ownership.NONE, 200));
        // Row: assignee calling list tasks (none) must get HTTP 200.
        rows.add(Arguments.of(Actor.ASSIGNEE, Endpoint.LIST_TASKS, Ownership.NONE, 200));
        // Row: assigner calling create task (none) must get HTTP 201.
        rows.add(Arguments.of(Actor.ASSIGNER, Endpoint.CREATE_TASK, Ownership.NONE, 201));
        // Row: assignee calling create task (none) must get HTTP 403.
        rows.add(Arguments.of(Actor.ASSIGNEE, Endpoint.CREATE_TASK, Ownership.NONE, 403));
        // Single-task endpoints.
        // Single-task endpoints. Numbers: assigner own/foreign/missing, then assignee own/foreign/missing.
        // Assigners may do everything; assignees only touch their own tasks (foreign and missing both look like 404, but write-only actions give 403).
        addRows(rows, Endpoint.GET_TASK, 200, 200, 404, 200, 404, 404);
        // Rows for this endpoint: expected statuses per actor and ownership.
        addRows(rows, Endpoint.UPDATE_TASK, 200, 200, 404, 403, 403, 403);
        // Rows for this endpoint: expected statuses per actor and ownership.
        addRows(rows, Endpoint.DELETE_TASK, 204, 204, 404, 403, 403, 403);
        // Rows for this endpoint: expected statuses per actor and ownership.
        addRows(rows, Endpoint.CHANGE_STATUS, 200, 200, 404, 200, 404, 404);
        // Rows for this endpoint: expected statuses per actor and ownership.
        addRows(rows, Endpoint.GET_HISTORY, 200, 200, 404, 200, 404, 404);
        // Rows for this endpoint: expected statuses per actor and ownership.
        addRows(rows, Endpoint.LIST_COMMENTS, 200, 200, 404, 200, 404, 404);
        // Rows for this endpoint: expected statuses per actor and ownership.
        addRows(rows, Endpoint.ADD_COMMENT, 201, 201, 404, 201, 404, 404);
        // Without a token every endpoint is 401; with a token but no application role it is 403 (A-07).
        // Every endpoint: no token = 401, a valid token without an application role = 403.
        for (Endpoint endpoint : Endpoint.values()) {
            // Local value ownership: endpoint.targetsTask() ? Ownership.OWN : Ownership.NONE.
            Ownership ownership = endpoint.targetsTask() ? Ownership.OWN : Ownership.NONE;
            // Row: anonymous calling endpoint (ownership) must get HTTP 401.
            rows.add(Arguments.of(Actor.ANONYMOUS, endpoint, ownership, 401));
            // Row: no_role calling endpoint (ownership) must get HTTP 403.
            rows.add(Arguments.of(Actor.NO_ROLE, endpoint, ownership, 403));
        }
        // Gives back rows.stream().
        return rows.stream();
    }

    // Helper: add the six rows (2 roles x 3 ownerships) for one endpoint.
    private static void addRows(List<Arguments> rows, Endpoint endpoint,
                                int assignerOwn, int assignerForeign, int assignerMissing,
                                int assigneeOwn, int assigneeForeign, int assigneeMissing) {
        // Row: assigner calling endpoint (own) must get HTTP assignerOwn.
        rows.add(Arguments.of(Actor.ASSIGNER, endpoint, Ownership.OWN, assignerOwn));
        // Row: assigner calling endpoint (foreign) must get HTTP assignerForeign.
        rows.add(Arguments.of(Actor.ASSIGNER, endpoint, Ownership.FOREIGN, assignerForeign));
        // Row: assigner calling endpoint (missing) must get HTTP assignerMissing.
        rows.add(Arguments.of(Actor.ASSIGNER, endpoint, Ownership.MISSING, assignerMissing));
        // Row: assignee calling endpoint (own) must get HTTP assigneeOwn.
        rows.add(Arguments.of(Actor.ASSIGNEE, endpoint, Ownership.OWN, assigneeOwn));
        // Row: assignee calling endpoint (foreign) must get HTTP assigneeForeign.
        rows.add(Arguments.of(Actor.ASSIGNEE, endpoint, Ownership.FOREIGN, assigneeForeign));
        // Row: assignee calling endpoint (missing) must get HTTP assigneeMissing.
        rows.add(Arguments.of(Actor.ASSIGNEE, endpoint, Ownership.MISSING, assigneeMissing));
    }

    // Helper: which task id (and its current assignee) a given ownership case should use.
    private TargetTask target(Ownership ownership) {
        // Pick the result by case.
        return switch (ownership) {
            // When the value is NONE, OWN:
            case NONE, OWN -> new TargetTask(bobsTask, TestUser.BOB.id());
            // When the value is FOREIGN:
            case FOREIGN -> new TargetTask(carolsTask, TestUser.CAROL.id());
            // When the value is MISSING:
            case MISSING -> new TargetTask(MISSING_ID, TestUser.BOB.id());
        };
    }

    /**
     * Fixed check order (README, Architecture): 401 token, 403 role, 400 body/params, 404 object, 409 state/version.
     */
    // A group of related tests inside this class.
    @Nested
    // Readable test name in reports: Check order
    @DisplayName("Check order")
    // Declares the class CheckOrder.
    class CheckOrder {

        // Marks the next method as a test that JUnit runs.
        @Test
        // Readable test name in reports: A-08: an assignee sending an invalid body to PUT on a foreign id gets 403, not 400 or 404
        @DisplayName("A-08: an assignee sending an invalid body to PUT on a foreign id gets 403, not 400 or 404")
        // An assignee sending an invalid body to an assigner-only endpoint gets 403: the role is checked before the body and before the lookup.
        void roleCheckPrecedesBodyAndObject() throws Exception {
            // Calls PUT "/api/tasks/{id}", carolsTask as BOB.
            mockMvc.perform(put("/api/tasks/{id}", carolsTask).with(TestUser.BOB.token())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.type").value("https://northwind.example/problems/forbidden"));
        }

        // Marks the next method as a test that JUnit runs.
        @Test
        // Readable test name in reports: A-08: an assignee deleting a non-numeric id gets 403, not 400
        @DisplayName("A-08: an assignee deleting a non-numeric id gets 403, not 400")
        // Even a non-numeric id gives 403 first for an assignee.
        void roleCheckPrecedesPathConversion() throws Exception {
            // Calls DELETE "/api/tasks/not-a-number" as BOB.
            mockMvc.perform(delete("/api/tasks/not-a-number").with(TestUser.BOB.token()))
                    .andExpect(status().isForbidden());
        }

        // Marks the next method as a test that JUnit runs.
        @Test
        // Readable test name in reports: SEC-05: an assignee changing a foreign task to a forbidden status gets 404 and learns not...
        @DisplayName("SEC-05: an assignee changing a foreign task to a forbidden status gets 404 and learns nothing")
        // Bob changing the status of Carol's DONE task gets a plain 404: no "currentStatus" or allowed moves are leaked.
        void ownershipPrecedesTransitionCheck() throws Exception {
            // Local value carolsDoneTask: fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE).
            long carolsDoneTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE);

            // Calls PATCH "/api/tasks/{id}/status", carolsDoneTask as BOB.
            mockMvc.perform(patch("/api/tasks/{id}/status", carolsDoneTask).with(TestUser.BOB.token())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TODO\",\"version\":0}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.currentStatus").doesNotExist())
                    .andExpect(jsonPath("$.allowedTransitions").doesNotExist());
            // Checks that fixtures.statusOf(carolsDoneTask) equals TaskStatus.DONE.
            assertThat(fixtures.statusOf(carolsDoneTask)).isEqualTo(TaskStatus.DONE);
        }

        // Marks the next method as a test that JUnit runs.
        @Test
        // Readable test name in reports: An invalid body is reported before the object lookup (400 before 404)
        @DisplayName("An invalid body is reported before the object lookup (400 before 404)")
        // For an assigner an invalid body is 400 even if the task does not exist.
        void bodyValidationPrecedesObjectLookup() throws Exception {
            // Calls PUT "/api/tasks/{id}", MISSING_ID as ALICE.
            mockMvc.perform(put("/api/tasks/{id}", MISSING_ID).with(TestUser.ALICE.token())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                    .andExpect(status().isBadRequest());
        }

        // Marks the next method as a test that JUnit runs.
        @Test
        // Readable test name in reports: The object lookup precedes the version check (404 before 409)
        @DisplayName("The object lookup precedes the version check (404 before 409)")
        // A missing task is 404, even though the version sent (42) would be wrong.
        void objectLookupPrecedesVersionCheck() throws Exception {
            // Calls PUT "/api/tasks/{id}", MISSING_ID as ALICE.
            mockMvc.perform(put("/api/tasks/{id}", MISSING_ID).with(TestUser.ALICE.token())
                            .contentType(MediaType.APPLICATION_JSON).content(updateBody(TestUser.BOB.id(), 42)))
                    .andExpect(status().isNotFound());
        }
    }

    // Helper: a valid update body for the given assignee and version.
    private static String updateBody(UUID assigneeId, long version) {
        // Return a JSON/text body used by the test.
        return """
                {"title":"Edited","priority":"LOW","dueDate":"2026-12-20","assigneeId":"%s","version":%d}"""
                .formatted(assigneeId, version);
    }

    // The callers that are tried: assigner, assignee, user without a role, and no token at all.
    enum Actor {
        // Enum constant ASSIGNER.
        ASSIGNER(TestUser.ALICE),
        ASSIGNEE(TestUser.BOB),
        NO_ROLE(TestUser.NOROLE),
        ANONYMOUS(null);

        // The test user behind this actor.
        private final TestUser user;

        // Constructor of Actor: Spring (or the caller) passes the dependencies in here.
        Actor(TestUser user) {
            // Stores user in the field user.
            this.user = user;
        }

        // Attach this actor's token (anonymous gets none).
        MockHttpServletRequestBuilder authenticate(MockHttpServletRequestBuilder request) {
            // Gives back user == null ? request : request.with(user.token()).
            return user == null ? request : request.with(user.token());
        }
    }

    // Whose task is targeted: not applicable, the caller's own, someone else's, or nonexistent.
    enum Ownership { NONE, OWN, FOREIGN, MISSING }

    // Every API endpoint as a constant.
    enum Endpoint {
        // Enum constant ME.
        ME,
        LIST_ASSIGNEES,
        LIST_TASKS,
        CREATE_TASK,
        GET_TASK,
        UPDATE_TASK,
        DELETE_TASK,
        CHANGE_STATUS,
        GET_HISTORY,
        LIST_COMMENTS,
        ADD_COMMENT;

        // True for the endpoints that act on one existing task.
        boolean targetsTask() {
            // Gives back ordinal() >= GET_TASK.ordinal().
            return ordinal() >= GET_TASK.ordinal();
        }

        /** A valid request, so the status reflects authorization only, never validation. */
        MockHttpServletRequestBuilder request(long taskId, UUID currentAssignee) {
            // Pick the result by case.
            return switch (this) {
                // When the value is ME:
                case ME -> get("/api/me");
                // When the value is LIST_ASSIGNEES:
                case LIST_ASSIGNEES -> get("/api/users/assignees");
                // When the value is LIST_TASKS:
                case LIST_TASKS -> get("/api/tasks");
                // When the value is CREATE_TASK:
                case CREATE_TASK -> post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"New","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                        .formatted(TestUser.BOB.id()));
                // When the value is GET_TASK:
                case GET_TASK -> get("/api/tasks/{id}", taskId);
                // When the value is UPDATE_TASK:
                case UPDATE_TASK -> put("/api/tasks/{id}", taskId).contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(currentAssignee, 0));
                // When the value is DELETE_TASK:
                case DELETE_TASK -> delete("/api/tasks/{id}", taskId);
                // When the value is CHANGE_STATUS:
                case CHANGE_STATUS -> patch("/api/tasks/{id}/status", taskId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"version\":0}");
                // When the value is GET_HISTORY:
                case GET_HISTORY -> get("/api/tasks/{id}/history", taskId);
                // When the value is LIST_COMMENTS:
                case LIST_COMMENTS -> get("/api/tasks/{id}/comments", taskId);
                // When the value is ADD_COMMENT:
                case ADD_COMMENT -> post("/api/tasks/{id}/comments", taskId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Looks good\"}");
            };
        }
    }

    // A task id plus its current assignee, bundled together.
    private record TargetTask(long id, UUID assignee) {
    }
}
