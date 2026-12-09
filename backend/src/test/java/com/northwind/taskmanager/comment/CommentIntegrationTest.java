package com.northwind.taskmanager.comment;

// Imports: test base, demo users, TaskStatus, HTTP and MockMvc helpers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.task.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of the comments endpoints.
class CommentIntegrationTest extends AbstractIntegrationTest {

    // Ids of two tasks: one assigned to Bob, one to Carol.
    private long bobsTask;
    private long carolsTask;

    // Before each test, insert the two tasks (the base class emptied the tables).
    @BeforeEach
    void createTasks() {
        bobsTask = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);
    }

    @Test
    @DisplayName("BON-04: an assignee comments on their own task; 201 with the comment and no Location")
    // Bob comments on his own task: 201, the text is trimmed, the author is Bob, and there is no Location header.
    void assigneeCommentsOnOwnTask() throws Exception {
        addComment(TestUser.BOB, bobsTask, "\"  Waiting for the logo files.  \"")
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.body").value("Waiting for the logo files."))
                .andExpect(jsonPath("$.author.username").value("bob"))
                .andExpect(jsonPath("$.author.fullName").value("Bob Brown"))
                .andExpect(jsonPath("$.createdAt").isString());
    }

    @Test
    @DisplayName("BON-04: comments are listed oldest first, with both roles taking part")
    // Alice and Bob both comment on Bob's task; the list returns them in order. The comment on Carol's task must not appear.
    void commentsAreListedOldestFirst() throws Exception {
        addComment(TestUser.ALICE, bobsTask, "\"First\"").andExpect(status().isCreated());
        addComment(TestUser.BOB, bobsTask, "\"Second\"").andExpect(status().isCreated());
        addComment(TestUser.ALICE, carolsTask, "\"Elsewhere\"").andExpect(status().isCreated());

        comments(TestUser.BOB, bobsTask)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].body").value(contains("First", "Second")))
                .andExpect(jsonPath("$[*].author.username").value(contains("alice", "bob")));
    }

    @Test
    @DisplayName("SEC-05: an assignee gets 404 reading or commenting on a foreign task, and nothing is stored")
    // Bob cannot read or comment on Carol's task: 404 (not 403) and nothing is stored.
    void foreignTaskIsNotFound() throws Exception {
        comments(TestUser.BOB, carolsTask)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"));
        addComment(TestUser.BOB, carolsTask, "\"Sneaky\"").andExpect(status().isNotFound());
        addComment(TestUser.ALICE, 999_999, "\"Nowhere\"").andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("select count(*) from task_comment", Integer.class)).isZero();
    }

    @Test
    @DisplayName("NFR-12: a missing, blank or too long body is a field error on body")
    // null, spaces only, and too long (2001 characters, or 2001 emoji) all give 400 with one error on field "body".
    void bodyIsValidated() throws Exception {
        String emoji = "🚀";
        for (String body : new String[] {"null", "\"   \"", "\"" + "x".repeat(2001) + "\"",
                "\"" + emoji.repeat(2001) + "\""}) {
            addComment(TestUser.ALICE, bobsTask, body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("https://northwind.example/problems/validation-error"))
                    .andExpect(jsonPath("$.errors", hasSize(1)))
                    .andExpect(jsonPath("$.errors[0].field").value("body"));
        }
        // Exactly 2000 emoji is the largest allowed comment.
        addComment(TestUser.ALICE, bobsTask, "\"" + emoji.repeat(2000) + "\"").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("A-09: deleting a task deletes its comments and history")
    // Deleting a task removes both its comments and its history.
    void commentsAndHistoryAreDeletedWithTask() throws Exception {
        addComment(TestUser.BOB, bobsTask, "\"On it\"").andExpect(status().isCreated());
        mockMvc.perform(patch("/api/tasks/{id}/status", bobsTask).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/tasks/{id}", bobsTask).with(TestUser.ALICE.token()))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select count(*) from task_comment", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from task_status_history", Integer.class)).isZero();
    }

    @Test
    @DisplayName("A-16: after reassignment the new assignee sees the earlier comments; the previous one gets 404")
    // After a reassignment (done directly in the database), the new assignee sees the old comments and the previous assignee gets 404.
    void reassignmentMovesCommentVisibility() throws Exception {
        addComment(TestUser.BOB, bobsTask, "\"Handing over\"").andExpect(status().isCreated());
        jdbc.update("update task set assignee_id = ? where id = ?", TestUser.CAROL.id(), bobsTask);
        fixtures.insertUser(TestUser.CAROL);

        comments(TestUser.CAROL, bobsTask).andExpect(jsonPath("$[0].body").value("Handing over"));
        comments(TestUser.BOB, bobsTask).andExpect(status().isNotFound());
    }

    // Helper: POST a comment; jsonBody is the raw JSON value so tests can send null or odd values.
    private ResultActions addComment(TestUser user, long taskId, String jsonBody) throws Exception {
        return mockMvc.perform(post("/api/tasks/{id}/comments", taskId).with(user.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":%s}".formatted(jsonBody)));
    }

    // Helper: GET the comments of a task as the given user.
    private ResultActions comments(TestUser user, long taskId) throws Exception {
        return mockMvc.perform(get("/api/tasks/{id}/comments", taskId).with(user.token()));
    }
}
