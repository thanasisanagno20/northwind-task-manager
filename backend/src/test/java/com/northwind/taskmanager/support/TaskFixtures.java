// Package of this file: com.northwind.taskmanager.support.
package com.northwind.taskmanager.support;

// Imports: the status enum, JDBC access and Java time types.
import com.northwind.taskmanager.task.TaskStatus;
// Spring: plain SQL helper.
import org.springframework.jdbc.core.JdbcTemplate;

// JDK: SQL timestamp type.
import java.sql.Timestamp;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;

/**
 * Inserts tasks straight into the database, so tests can set up any status and creation time without depending on
 * the endpoints under test. Every task is created by Alice.
 */
// A utility for tests; all methods write straight to the database.
public final class TaskFixtures {

    /** Far enough ahead that fixture tasks are never overdue unless a test asks for it. */
    // A date far in the future.
    public static final LocalDate FUTURE_DUE_DATE = LocalDate.of(2099, 1, 31);

    // SQL access shared with the test.
    private final JdbcTemplate jdbc;

    // Package-private: only the test base class creates it.
    TaskFixtures(JdbcTemplate jdbc) {
        // Stores jdbc in the field jdbc.
        this.jdbc = jdbc;
    }

    // Shortest form: a task for this assignee with this status, created now.
    public long insertTask(TestUser assignee, TaskStatus status) {
        // Gives back insertTask("Task for " + assignee.username(), assignee, sta....
        return insertTask("Task for " + assignee.username(), assignee, status, Instant.now(), FUTURE_DUE_DATE);
    }

    // Same with an explicit title and creation time (used to test newest-first ordering).
    public long insertTask(String title, TestUser assignee, TaskStatus status, Instant createdAt) {
        // Gives back insertTask(title, assignee, status, createdAt, FUTURE_DUE_D....
        return insertTask(title, assignee, status, createdAt, FUTURE_DUE_DATE);
    }

    // The full form; the others call it. Returns the new task's id.
    public long insertTask(String title, TestUser assignee, TaskStatus status, Instant createdAt, LocalDate dueDate) {
        // The foreign keys need the two people to exist in app_user first.
        insertUser(assignee);
        // Insert this user row so foreign keys work.
        insertUser(TestUser.ALICE);
        // "returning id" makes PostgreSQL send back the generated id. created_at and updated_at get the same value.
        return jdbc.queryForObject("""
                        insert into task (title, description, priority, status, due_date, assignee_id, created_by_id,
                                          created_at, updated_at)
                        values (?, 'Fixture description', 'MEDIUM', ?, ?, ?, ?, ?, ?)
                        returning id""", Long.class,
                title, status.name(), dueDate, assignee.id(), TestUser.ALICE.id(),
                Timestamp.from(createdAt), Timestamp.from(createdAt));
    }

    // Reads a task's current status from the database (to verify what an endpoint did).
    public TaskStatus statusOf(long taskId) {
        // Gives back TaskStatus.valueOf(jdbc.queryForObject("select status from ....
        return TaskStatus.valueOf(jdbc.queryForObject("select status from task where id = ?", String.class, taskId));
    }

    // Reads a task's optimistic-locking version.
    public long versionOf(long taskId) {
        // Gives back jdbc.queryForObject("select version from task where id = ?"....
        return jdbc.queryForObject("select version from task where id = ?", Long.class, taskId);
    }

    // "on conflict do nothing": inserting an existing user is not an error, so the call can be repeated.
    public void insertUser(TestUser user) {
        // Run SQL directly on the test database: insert into app_user (id, username, full_name) values (?....
        jdbc.update("insert into app_user (id, username, full_name) values (?, ?, ?) on conflict (id) do nothing",
                user.id(), user.username(), user.fullName());
    }
}
