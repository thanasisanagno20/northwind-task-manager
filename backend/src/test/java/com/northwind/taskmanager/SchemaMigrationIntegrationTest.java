package com.northwind.taskmanager;

import com.northwind.taskmanager.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the constraints of V1 that the application relies on but never exercises on its happy paths. */
class SchemaMigrationIntegrationTest extends AbstractIntegrationTest {

    private static final UUID USER_ID = UUID.fromString("5c4e0000-0000-4000-8000-000000000001");

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("delete from task");
        jdbc.update("delete from app_user");
        jdbc.update("insert into app_user (id, username, full_name) values (?, 'schema-user', 'Schema User')", USER_ID);
    }

    @Test
    @DisplayName("A-09: deleting a task cascades to its status history and comments")
    void deletingTaskCascadesToHistoryAndComments() {
        long taskId = insertTask("Write report", "TODO");
        jdbc.update("""
                insert into task_status_history (task_id, from_status, to_status, changed_by_id, changed_at)
                values (?, null, 'TODO', ?, now())""", taskId, USER_ID);
        jdbc.update("insert into task_comment (task_id, author_id, body, created_at) values (?, ?, 'Hi', now())",
                taskId, USER_ID);

        jdbc.update("delete from task where id = ?", taskId);

        assertThat(count("task_status_history")).isZero();
        assertThat(count("task_comment")).isZero();
    }

    @Test
    @DisplayName("ADR-009: a new task row starts at version 0")
    void versionDefaultsToZero() {
        long taskId = insertTask("Write report", "TODO");

        assertThat(jdbc.queryForObject("select version from task where id = ?", Long.class, taskId)).isZero();
    }

    @Test
    @DisplayName("FR-40: the database rejects a status outside the four known values")
    void unknownStatusIsRejected() {
        assertThatThrownBy(() -> insertTask("Write report", "CANCELLED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_task_status");
    }

    @Test
    @DisplayName("NFR-12: the database rejects a blank title")
    void blankTitleIsRejected() {
        assertThatThrownBy(() -> insertTask("   ", "TODO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_task_title_not_blank");
    }

    private long insertTask(String title, String status) {
        return jdbc.queryForObject("""
                insert into task (title, priority, status, due_date, assignee_id, created_by_id, created_at, updated_at)
                values (?, 'HIGH', ?, current_date, ?, ?, now(), now())
                returning id""", Long.class, title, status, USER_ID, USER_ID);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
