package com.northwind.taskmanager.seed;

import com.northwind.taskmanager.common.time.BusinessTimeProperties;
import com.northwind.taskmanager.task.Priority;
import com.northwind.taskmanager.task.TaskStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Loads demo tasks so every part of the UI can be shown right after the first start (A-15, EV-10).
 *
 * <p>Runs at most once per database: a {@code data_seed} marker row is claimed in the same transaction as the inserts.
 * It loads nothing if tasks already exist, so real data is never mixed with or changed by demo data, and it does not
 * come back after the demo tasks are deleted. Due dates are relative to today in the business zone, so the overdue
 * examples are correct whenever the demo is run. Users are the fixed-id users of the shipped Keycloak realm.
 */
@Component
public class DemoDataSeeder {

    static final String SEED_NAME = "demo-tasks-v1";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final SeedUser ALICE =
            new SeedUser("a11ce000-0000-4000-8000-000000000001", "alice", "Alice Anderson");
    private static final SeedUser BOB = new SeedUser("b0b00000-0000-4000-8000-000000000002", "bob", "Bob Brown");
    private static final SeedUser CAROL =
            new SeedUser("ca201000-0000-4000-8000-000000000003", "carol", "Carol Clark");
    private static final SeedUser DAVE = new SeedUser("da7e0000-0000-4000-8000-000000000004", "dave", "Dave Davis");

    /** Due dates are days from today; creation is days before now. */
    private static final List<SeedTask> TASKS = List.of(
            new SeedTask("Renew the SSL certificate for the intranet",
                    "The current certificate expires soon. Request a new one from IT and install it on both servers.",
                    Priority.HIGH, TaskStatus.TODO, -1, CAROL, 6),
            new SeedTask("Prepare the Q4 sprint review deck",
                    "Summarise delivered features, open risks and the velocity chart for Friday's review.",
                    Priority.HIGH, TaskStatus.IN_PROGRESS, -2, BOB, 8),
            new SeedTask("Update the onboarding checklist",
                    "Add the new security training and the laptop hand-over steps.",
                    Priority.MEDIUM, TaskStatus.BLOCKED, 3, DAVE, 5),
            new SeedTask("Fix broken links in the customer FAQ",
                    null,
                    Priority.LOW, TaskStatus.DONE, -5, BOB, 12),
            new SeedTask("Order replacement laptop batteries",
                    "Three laptops in the support team no longer hold a charge.",
                    Priority.MEDIUM, TaskStatus.TODO, 0, CAROL, 3),
            new SeedTask("Draft the 2027 training budget",
                    "Collect course requests from each team and estimate costs per quarter.",
                    Priority.HIGH, TaskStatus.IN_PROGRESS, 7, DAVE, 4),
            new SeedTask("Review the supplier contract renewal",
                    "Check the new price list and the termination clause before signing.",
                    Priority.MEDIUM, TaskStatus.DONE, 2, CAROL, 9),
            new SeedTask("Archive closed support tickets",
                    "Move tickets closed before July to the archive project.",
                    Priority.LOW, TaskStatus.TODO, 14, BOB, 2),
            new SeedTask("Set up alerts for the order service",
                    "Alert on error rate above 2% and on queue length above 500.",
                    Priority.MEDIUM, TaskStatus.TODO, 10, DAVE, 1));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final ZoneId zone;

    DemoDataSeeder(JdbcTemplate jdbc, PlatformTransactionManager transactionManager, Clock clock,
                   BusinessTimeProperties businessTime) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.zone = businessTime.timeZone();
    }

    /** Loads the demo data unless it was loaded before or tasks already exist. Returns whether it loaded anything. */
    public boolean seed() {
        return Boolean.TRUE.equals(transaction.execute(status -> seedOnce()));
    }

    private boolean seedOnce() {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        int claimed = jdbc.update("insert into data_seed (name, applied_at) values (?, ?) on conflict do nothing",
                SEED_NAME, Timestamp.from(now));
        if (claimed == 0) {
            log.debug("Demo data already loaded once; skipping");
            return false;
        }
        Integer existingTasks = jdbc.queryForObject("select count(*) from task", Integer.class);
        if (existingTasks != null && existingTasks > 0) {
            log.info("Tasks already exist; demo data not loaded and will not be loaded later");
            return false;
        }
        for (SeedUser user : List.of(ALICE, BOB, CAROL, DAVE)) {
            jdbc.update("insert into app_user (id, username, full_name) values (?, ?, ?) on conflict do nothing",
                    user.id(), user.username(), user.fullName());
        }
        LocalDate today = LocalDate.ofInstant(now, zone);
        long blockedTaskId = 0;
        long deckTaskId = 0;
        for (SeedTask task : TASKS) {
            long id = insertTask(task, today, now);
            if (task.status() == TaskStatus.BLOCKED) {
                blockedTaskId = id;
            }
            if (task.status() == TaskStatus.IN_PROGRESS && task.assignee() == BOB) {
                deckTaskId = id;
            }
        }
        Instant commentsStart = now.minus(Duration.ofDays(2));
        insertComment(blockedTaskId, DAVE, "Waiting for HR to send the new security training material.",
                commentsStart);
        insertComment(blockedTaskId, ALICE, "I have asked HR to send it by Friday.",
                commentsStart.plus(Duration.ofHours(3)));
        insertComment(deckTaskId, BOB, "Slides 1 to 8 are done; waiting for the sales numbers.",
                commentsStart.plus(Duration.ofHours(5)));
        log.info("Loaded {} demo tasks", TASKS.size());
        return true;
    }

    /** Inserts the task with a history that leads to its status: created as TODO, then moved by its assignee. */
    private long insertTask(SeedTask task, LocalDate today, Instant now) {
        Instant createdAt = now.minus(Duration.ofDays(task.createdDaysAgo()));
        List<TaskStatus> path = switch (task.status()) {
            case TODO -> List.of();
            case IN_PROGRESS -> List.of(TaskStatus.IN_PROGRESS);
            case BLOCKED -> List.of(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED);
            case DONE -> List.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE);
        };
        Instant updatedAt = createdAt.plus(Duration.ofHours(4L * path.size()));
        Long id = jdbc.queryForObject("""
                        insert into task (title, description, priority, status, due_date, assignee_id, created_by_id,
                                          created_at, updated_at, version)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        returning id""", Long.class,
                task.title(), task.description(), task.priority().name(), task.status().name(),
                today.plusDays(task.dueInDays()), task.assignee().id(), ALICE.id(), Timestamp.from(createdAt),
                Timestamp.from(updatedAt), path.size());
        insertHistory(id, null, TaskStatus.TODO, ALICE, createdAt);
        TaskStatus from = TaskStatus.TODO;
        for (int step = 0; step < path.size(); step++) {
            insertHistory(id, from, path.get(step), task.assignee(), createdAt.plus(Duration.ofHours(4L * (step + 1))));
            from = path.get(step);
        }
        return id;
    }

    private void insertHistory(long taskId, TaskStatus from, TaskStatus to, SeedUser by, Instant at) {
        jdbc.update("""
                        insert into task_status_history (task_id, from_status, to_status, changed_by_id, changed_at)
                        values (?, ?, ?, ?, ?)""",
                taskId, from == null ? null : from.name(), to.name(), by.id(), Timestamp.from(at));
    }

    private void insertComment(long taskId, SeedUser author, String body, Instant at) {
        jdbc.update("insert into task_comment (task_id, author_id, body, created_at) values (?, ?, ?, ?)",
                taskId, author.id(), body, Timestamp.from(at));
    }

    private record SeedUser(UUID id, String username, String fullName) {

        SeedUser(String id, String username, String fullName) {
            this(UUID.fromString(id), username, fullName);
        }
    }

    private record SeedTask(String title, String description, Priority priority, TaskStatus status, int dueInDays,
                            SeedUser assignee, int createdDaysAgo) {
    }
}
