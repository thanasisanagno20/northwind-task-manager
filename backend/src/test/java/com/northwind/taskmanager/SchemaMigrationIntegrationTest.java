// Package of this file: com.northwind.taskmanager.
package com.northwind.taskmanager;

// Imports: test base and Spring's database exception type.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// JUnit: runs before every test.
import org.junit.jupiter.api.BeforeEach;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: a database constraint was violated.
import org.springframework.dao.DataIntegrityViolationException;

// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the constraints of V1 that the application relies on but never exercises on its happy paths. */
// Tests the database schema itself (foreign keys, defaults, CHECK constraints), using raw SQL.
class SchemaMigrationIntegrationTest extends AbstractIntegrationTest {

    // One user referenced by every row the tests insert.
    private static final UUID USER_ID = UUID.fromString("5c4e0000-0000-4000-8000-000000000001");

    // Before each test: insert that user (the tables are emptied by the base class first).
    @BeforeEach
    void insertUser() {
        // Run SQL directly on the test database: insert into app_user (id, username, full_name) values (?....
        jdbc.update("insert into app_user (id, username, full_name) values (?, 'schema-user', 'Schema User')", USER_ID);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-09: deleting a task cascades to its status history and comments
    @DisplayName("A-09: deleting a task cascades to its status history and comments")
    // Deleting a task must also delete its history and comments (ON DELETE CASCADE).
    void deletingTaskCascadesToHistoryAndComments() {
        // Local value taskId: insertTask("Write report", "TODO").
        long taskId = insertTask("Write report", "TODO");
        // Run SQL directly on the test database.
        jdbc.update("""
                insert into task_status_history (task_id, from_status, to_status, changed_by_id, changed_at)
                values (?, null, 'TODO', ?, now())""", taskId, USER_ID);
        // Run SQL directly on the test database: insert into task_comment (task_id, author_id, body, crea....
        jdbc.update("insert into task_comment (task_id, author_id, body, created_at) values (?, ?, 'Hi', now())",
                taskId, USER_ID);

        // Delete the task; the child rows must disappear with it.
        jdbc.update("delete from task where id = ?", taskId);

        // Checks that count("task_status_history") is zero.
        assertThat(count("task_status_history")).isZero();
        // Checks that count("task_comment") is zero.
        assertThat(count("task_comment")).isZero();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-009: a new task row starts at version 0
    @DisplayName("ADR-009: a new task row starts at version 0")
    // The optimistic-locking version column starts at 0.
    void versionDefaultsToZero() {
        // Local value taskId: insertTask("Write report", "TODO").
        long taskId = insertTask("Write report", "TODO");

        // Checks that jdbc.queryForObject("select version fro... is zero.
        assertThat(jdbc.queryForObject("select version from task where id = ?", Long.class, taskId)).isZero();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-40: the database rejects a status outside the four known values
    @DisplayName("FR-40: the database rejects a status outside the four known values")
    // The database itself refuses an invalid status (a CHECK constraint), even if application code were wrong.
    void unknownStatusIsRejected() {
        // Assertion: assertThatThrownBy(() -> insertTask("Write report", "CANCELLED"))
        assertThatThrownBy(() -> insertTask("Write report", "CANCELLED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_task_status");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: the database rejects a blank title
    @DisplayName("NFR-12: the database rejects a blank title")
    // And refuses a blank title.
    void blankTitleIsRejected() {
        // Assertion: assertThatThrownBy(() -> insertTask(" ", "TODO"))
        assertThatThrownBy(() -> insertTask("   ", "TODO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_task_title_not_blank");
    }

    // Helper: raw insert of a task owned by the test user; returns its id.
    private long insertTask(String title, String status) {
        // Read a value straight from the database to check what was stored.
        return jdbc.queryForObject("""
                insert into task (title, priority, status, due_date, assignee_id, created_by_id, created_at, updated_at)
                values (?, 'HIGH', ?, current_date, ?, ?, now(), now())
                returning id""", Long.class, title, status, USER_ID, USER_ID);
    }

    // Helper: row count of a table.
    private int count(String table) {
        // Gives back jdbc.queryForObject("select count(*) from " + table, Intege....
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
