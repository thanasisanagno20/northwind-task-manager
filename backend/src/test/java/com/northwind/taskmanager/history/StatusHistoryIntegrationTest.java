package com.northwind.taskmanager.history;

import com.jayway.jsonpath.JsonPath;
import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.task.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StatusHistoryIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("BON-03: creating a task records null -> TODO by the creator")
    void creationIsRecorded() throws Exception {
        long id = createTaskFor(TestUser.BOB);

        history(TestUser.ALICE, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].fromStatus").value(nullValue()))
                .andExpect(jsonPath("$[0].toStatus").value("TODO"))
                .andExpect(jsonPath("$[0].changedBy.username").value("alice"))
                .andExpect(jsonPath("$[0].changedBy.fullName").value("Alice Anderson"))
                .andExpect(jsonPath("$[0].changedAt").isString());
    }

    @Test
    @DisplayName("BON-03: every status change is recorded with its actor, oldest first")
    void statusChangesAreRecordedOldestFirst() throws Exception {
        long id = createTaskFor(TestUser.BOB);
        changeStatus(TestUser.BOB, id, "IN_PROGRESS").andExpect(status().isOk());
        changeStatus(TestUser.BOB, id, "DONE").andExpect(status().isOk());
        changeStatus(TestUser.ALICE, id, "TODO").andExpect(status().isOk());

        history(TestUser.BOB, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fromStatus").value(contains(null, "TODO", "IN_PROGRESS", "DONE")))
                .andExpect(jsonPath("$[*].toStatus").value(contains("TODO", "IN_PROGRESS", "DONE", "TODO")))
                .andExpect(jsonPath("$[*].changedBy.username").value(contains("alice", "bob", "bob", "alice")));
    }

    @Test
    @DisplayName("BON-03: a rejected transition leaves no history entry")
    void rejectedTransitionIsNotRecorded() throws Exception {
        long id = createTaskFor(TestUser.BOB);

        changeStatus(TestUser.BOB, id, "DONE").andExpect(status().isConflict());

        history(TestUser.ALICE, id).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("SEC-05: an assignee gets 404 for a foreign task's history; missing tasks are 404 for everyone")
    void historyFollowsTaskVisibility() throws Exception {
        long carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);

        history(TestUser.BOB, carolsTask)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"));
        history(TestUser.CAROL, carolsTask).andExpect(status().isOk());
        history(TestUser.ALICE, 999_999).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A-09: deleting a task deletes its history")
    void historyIsDeletedWithTask() throws Exception {
        long id = createTaskFor(TestUser.BOB);

        mockMvc.perform(delete("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select count(*) from task_status_history", Integer.class)).isZero();
    }

    private long createTaskFor(TestUser assignee) throws Exception {
        String body = mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"History","priority":"LOW","dueDate":"2026-12-20","assigneeId":"%s"}"""
                                .formatted(assignee.id())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions changeStatus(TestUser user, long id, String target) throws Exception {
        return mockMvc.perform(patch("/api/tasks/{id}/status", id).with(user.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\",\"version\":%d}".formatted(target, fixtures.versionOf(id))));
    }

    private ResultActions history(TestUser user, long id) throws Exception {
        return mockMvc.perform(get("/api/tasks/{id}/history", id).with(user.token()));
    }
}
