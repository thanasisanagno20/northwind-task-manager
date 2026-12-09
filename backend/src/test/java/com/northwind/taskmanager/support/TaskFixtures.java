package com.northwind.taskmanager.support;

import com.northwind.taskmanager.task.TaskStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Inserts tasks straight into the database, so tests can set up any status and creation time without depending on
 * the endpoints under test. Every task is created by Alice.
 */
public final class TaskFixtures {

    /** Far enough ahead that fixture tasks are never overdue unless a test asks for it. */
    public static final LocalDate FUTURE_DUE_DATE = LocalDate.of(2099, 1, 31);

    private final JdbcTemplate jdbc;

    TaskFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insertTask(TestUser assignee, TaskStatus status) {
        return insertTask("Task for " + assignee.username(), assignee, status, Instant.now(), FUTURE_DUE_DATE);
    }

    public long insertTask(String title, TestUser assignee, TaskStatus status, Instant createdAt) {
        return insertTask(title, assignee, status, createdAt, FUTURE_DUE_DATE);
    }

    public long insertTask(String title, TestUser assignee, TaskStatus status, Instant createdAt, LocalDate dueDate) {
        insertUser(assignee);
        insertUser(TestUser.ALICE);
        return jdbc.queryForObject("""
                        insert into task (title, description, priority, status, due_date, assignee_id, created_by_id,
                                          created_at, updated_at)
                        values (?, 'Fixture description', 'MEDIUM', ?, ?, ?, ?, ?, ?)
                        returning id""", Long.class,
                title, status.name(), dueDate, assignee.id(), TestUser.ALICE.id(),
                Timestamp.from(createdAt), Timestamp.from(createdAt));
    }

    public TaskStatus statusOf(long taskId) {
        return TaskStatus.valueOf(jdbc.queryForObject("select status from task where id = ?", String.class, taskId));
    }

    public long versionOf(long taskId) {
        return jdbc.queryForObject("select version from task where id = ?", Long.class, taskId);
    }

    public void insertUser(TestUser user) {
        jdbc.update("insert into app_user (id, username, full_name) values (?, ?, ?) on conflict (id) do nothing",
                user.id(), user.username(), user.fullName());
    }
}
