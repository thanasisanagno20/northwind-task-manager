package com.northwind.taskmanager.history;

import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.task.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The history insert and the task change share one transaction (BON-03, architecture.md §8): when writing the history
 * row fails, the task change must be rolled back too. Uses its own application context with a failing repository.
 */
class StatusHistoryAtomicityIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private StatusChangeRepository statusChangeRepository;

    @BeforeEach
    void failHistoryWrites() {
        when(statusChangeRepository.save(any())).thenThrow(new DataIntegrityViolationException("history write failed"));
    }

    @Test
    @DisplayName("BON-03: a failed history insert on create leaves no task behind")
    void createIsRolledBack() throws Exception {
        mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Atomic","priority":"LOW","dueDate":"2026-12-20","assigneeId":"%s"}"""
                                .formatted(TestUser.BOB.id())))
                .andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForObject("select count(*) from task", Integer.class)).isZero();
    }

    @Test
    @DisplayName("BON-03: a failed history insert on a status change keeps the old status and version")
    void statusChangeIsRolledBack() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isInternalServerError());

        assertThat(fixtures.statusOf(id)).isEqualTo(TaskStatus.TODO);
        assertThat(jdbc.queryForObject("select version from task where id = ?", Long.class, id)).isZero();
    }
}
