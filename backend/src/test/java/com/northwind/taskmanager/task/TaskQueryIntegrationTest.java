package com.northwind.taskmanager.task;

// Imports: test base, demo users, JSON matchers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;

// Hamcrest: collection contains these items in order.
import static org.hamcrest.Matchers.contains;
// Hamcrest: contains these items in any order.
import static org.hamcrest.Matchers.containsInAnyOrder;
// Hamcrest: collection is empty.
import static org.hamcrest.Matchers.empty;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// Spring test: check or set the request or response body.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of reading tasks (list with filters, and single task).
class TaskQueryIntegrationTest extends AbstractIntegrationTest {

    // A fixed creation time as the base for ordering tests.
    private static final Instant T0 = Instant.parse("2026-12-01T09:00:00Z");

    @Test
    @DisplayName("FR-10: an assigner sees every task")
    // Alice (assigner) gets every task; the version field is present (0).
    void assignerSeesAllTasks() throws Exception {
        fixtures.insertTask("Bob's task", TestUser.BOB, TaskStatus.TODO, T0);
        fixtures.insertTask("Carol's task", TestUser.CAROL, TaskStatus.DONE, T0.plusSeconds(1));

        mockMvc.perform(get("/api/tasks").with(TestUser.ALICE.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Bob's task", "Carol's task")))
                .andExpect(jsonPath("$[*].version", contains(0, 0)));
    }

    @Test
    @DisplayName("FR-11/FR-30: an assignee sees only tasks assigned to them")
    // Bob gets only the tasks assigned to him.
    void assigneeSeesOnlyOwnTasks() throws Exception {
        fixtures.insertTask("Bob's task", TestUser.BOB, TaskStatus.TODO, T0);
        fixtures.insertTask("Carol's task", TestUser.CAROL, TaskStatus.TODO, T0);

        mockMvc.perform(get("/api/tasks").with(TestUser.BOB.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Bob's task")));
    }

    @Test
    @DisplayName("SEC-06: an assignee asking for another assignee's tasks still gets only their own")
    // Bob asks for Carol's tasks through the assigneeId filter: the server ignores it and still returns only Bob's.
    void assigneeCannotWidenListWithAssigneeFilter() throws Exception {
        fixtures.insertTask("Bob's task", TestUser.BOB, TaskStatus.TODO, T0);
        fixtures.insertTask("Carol's task", TestUser.CAROL, TaskStatus.TODO, T0);

        mockMvc.perform(get("/api/tasks").param("assigneeId", TestUser.CAROL.id().toString())
                        .with(TestUser.BOB.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Bob's task")));
    }

    @Test
    @DisplayName("FR-12: tasks are sorted by creation time descending, id descending on ties")
    // Newest creation time first; for equal times the higher id first. Both roles get the same order.
    void sortedNewestFirst() throws Exception {
        fixtures.insertTask("oldest", TestUser.BOB, TaskStatus.TODO, T0);
        fixtures.insertTask("newest", TestUser.BOB, TaskStatus.TODO, T0.plusSeconds(60));
        fixtures.insertTask("middle, inserted first", TestUser.BOB, TaskStatus.TODO, T0.plusSeconds(30));
        fixtures.insertTask("middle, inserted second", TestUser.BOB, TaskStatus.TODO, T0.plusSeconds(30));

        for (TestUser viewer : new TestUser[] {TestUser.ALICE, TestUser.BOB}) {
            mockMvc.perform(get("/api/tasks").with(viewer.token()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].title",
                            contains("newest", "middle, inserted second", "middle, inserted first", "oldest")));
        }
    }

    @Test
    @DisplayName("FR-24/FR-25: an assigner can filter by status and assignee, combined with AND")
    // Status and assignee filters work alone and combined with AND.
    void assignerFilters() throws Exception {
        fixtures.insertTask("Bob todo", TestUser.BOB, TaskStatus.TODO, T0);
        fixtures.insertTask("Bob done", TestUser.BOB, TaskStatus.DONE, T0);
        fixtures.insertTask("Carol done", TestUser.CAROL, TaskStatus.DONE, T0);

        mockMvc.perform(get("/api/tasks").param("status", "DONE").with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Bob done", "Carol done")));
        mockMvc.perform(get("/api/tasks").param("assigneeId", TestUser.BOB.id().toString())
                        .with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Bob todo", "Bob done")));
        mockMvc.perform(get("/api/tasks").param("status", "DONE").param("assigneeId", TestUser.BOB.id().toString())
                        .with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$[*].title", contains("Bob done")));
    }

    @Test
    @DisplayName("FR-24: an assignee may filter their own tasks by status")
    // An assignee can filter their own tasks by status.
    void assigneeFiltersByStatus() throws Exception {
        fixtures.insertTask("Bob todo", TestUser.BOB, TaskStatus.TODO, T0);
        fixtures.insertTask("Bob blocked", TestUser.BOB, TaskStatus.BLOCKED, T0);

        mockMvc.perform(get("/api/tasks").param("status", "BLOCKED").with(TestUser.BOB.token()))
                .andExpect(jsonPath("$[*].title", contains("Bob blocked")));
    }

    @Test
    @DisplayName("FR-13/FR-42/FR-45: a list row has all columns, overdue flag and role-specific transitions")
    // The exact JSON of a list row: all columns, overdue=true for a past due date on an open task, and the moves allowed for an assignee.
    void summaryShape() throws Exception {
        fixtures.insertTask("Late report", TestUser.BOB, TaskStatus.IN_PROGRESS, T0, LocalDate.of(2020, 1, 1));

        mockMvc.perform(get("/api/tasks").with(TestUser.BOB.token()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":1,"title":"Late report","status":"IN_PROGRESS","priority":"MEDIUM",
                          "dueDate":"2020-01-01","overdue":true,
                          "assignee":{"id":"b0b00000-0000-4000-8000-000000000002","username":"bob",
                                      "fullName":"Bob Brown"},
                          "createdBy":{"id":"a11ce000-0000-4000-8000-000000000001","username":"alice",
                                       "fullName":"Alice Anderson"},
                          "createdAt":"2026-12-01T09:00:00Z","version":0,
                          "allowedTransitions":["BLOCKED","DONE"]}]""", true));
    }

    @Test
    @DisplayName("FR-31: an assignee opens their own task with all details")
    // The detail view of one's own task includes description, creator, update time, version and allowed moves.
    void assigneeGetsOwnTaskDetails() throws Exception {
        long id = fixtures.insertTask("Bob's task", TestUser.BOB, TaskStatus.TODO, T0);

        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.BOB.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.description").value("Fixture description"))
                .andExpect(jsonPath("$.createdBy.username").value("alice"))
                .andExpect(jsonPath("$.updatedAt").value("2026-12-01T09:00:00Z"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.allowedTransitions", contains("IN_PROGRESS")));
    }

    @Test
    @DisplayName("SEC-05/FR-34: an assignee gets 404 for another assignee's task, same as for a missing one")
    // Someone else's task and a non-existent task look identical (404 not-found), so ids cannot be probed.
    void foreignTaskLooksMissing() throws Exception {
        long carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);

        mockMvc.perform(get("/api/tasks/{id}", carolsTask).with(TestUser.BOB.token()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"));
        mockMvc.perform(get("/api/tasks/{id}", 999_999).with(TestUser.BOB.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"));
    }

    @Test
    @DisplayName("FR-10: an assigner opens any task")
    // An assigner can open any task.
    void assignerGetsAnyTask() throws Exception {
        long carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);

        mockMvc.perform(get("/api/tasks/{id}", carolsTask).with(TestUser.ALICE.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.username").value("carol"));
    }

    @Test
    @DisplayName("An empty database yields an empty list, not an error")
    // No tasks is a normal answer (an empty list), not an error.
    void emptyList() throws Exception {
        mockMvc.perform(get("/api/tasks").with(TestUser.ALICE.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
    }
}
