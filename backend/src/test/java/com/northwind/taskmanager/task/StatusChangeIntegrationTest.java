package com.northwind.taskmanager.task;

import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StatusChangeIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("FR-32: an assignee moves their own task along an allowed transition")
    void assigneeAdvancesOwnTask() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        changeStatus(TestUser.BOB, id, "IN_PROGRESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.allowedTransitions", contains("BLOCKED", "DONE")));
    }

    @Test
    @DisplayName("FR-41: an assignee skipping a step gets 409 naming the current status and allowed targets")
    void assigneeCannotSkipToDone() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        changeStatus(TestUser.BOB, id, "DONE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/invalid-status-transition"))
                .andExpect(jsonPath("$.detail")
                        .value("Cannot change status from TODO to DONE. Allowed from TODO: IN_PROGRESS."))
                .andExpect(jsonPath("$.currentStatus").value("TODO"))
                .andExpect(jsonPath("$.allowedTransitions", contains("IN_PROGRESS")));
        assertThat(fixtures.statusOf(id)).isEqualTo(TaskStatus.TODO);
    }

    @Test
    @DisplayName("A-03: an assignee cannot reopen a DONE task")
    void assigneeCannotReopen() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.DONE);

        changeStatus(TestUser.BOB, id, "TODO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.allowedTransitions", empty()));
    }

    @Test
    @DisplayName("FR-26/A-02: an assigner may reopen a DONE task")
    void assignerReopensDoneTask() throws Exception {
        long id = fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE);

        changeStatus(TestUser.ALICE, id, "TODO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.allowedTransitions", contains("IN_PROGRESS", "BLOCKED", "DONE")));
    }

    @Test
    @DisplayName("ADR-006: setting the current status again is a 409, also for an assigner")
    void sameStatusIsRejected() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.BLOCKED);

        changeStatus(TestUser.ALICE, id, "BLOCKED").andExpect(status().isConflict());
        changeStatus(TestUser.BOB, id, "BLOCKED").andExpect(status().isConflict());
    }

    @Test
    @DisplayName("SEC-05: a foreign task answers 404 before the transition check, leaking no status")
    void foreignTaskIsNotFoundEvenForInvalidTransition() throws Exception {
        long carolsDoneTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE);

        changeStatus(TestUser.BOB, carolsDoneTask, "TODO")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"))
                .andExpect(jsonPath("$.detail", not(containsString("DONE"))));
        assertThat(fixtures.statusOf(carolsDoneTask)).isEqualTo(TaskStatus.DONE);
    }

    @Test
    @DisplayName("A missing task answers 404")
    void missingTask() throws Exception {
        changeStatus(TestUser.ALICE, 999_999, "DONE").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("NFR-12: a missing status is a 400")
    void missingStatusIsRejected() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("ADR-009: a status change bumps the version, so an edit form opened before it gets 409")
    void statusChangeInvalidatesOpenEditForm() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        changeStatus(TestUser.BOB, id, "IN_PROGRESS").andExpect(status().isOk());

        mockMvc.perform(put("/api/tasks/{id}", id).with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Edited","priority":"LOW","dueDate":"2026-12-20",
                                 "assigneeId":"%s","version":0}""".formatted(TestUser.BOB.id())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));
    }

    private ResultActions changeStatus(TestUser caller, long taskId, String status) throws Exception {
        return mockMvc.perform(patch("/api/tasks/{id}/status", taskId).with(caller.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}"));
    }
}
