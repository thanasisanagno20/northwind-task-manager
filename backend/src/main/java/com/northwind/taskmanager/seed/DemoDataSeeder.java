// Package of this file: com.northwind.taskmanager.seed.
package com.northwind.taskmanager.seed;

// Our own class BusinessTimeProperties (package common.time).
import com.northwind.taskmanager.common.time.BusinessTimeProperties;
// Our own class Priority (package task).
import com.northwind.taskmanager.task.Priority;
// Our own class TaskStatus (package task).
import com.northwind.taskmanager.task.TaskStatus;
// Logging handle for the class (SLF4J or Logback flavour, see usage).
import org.slf4j.Logger;
// SLF4J: creates a logger for a class.
import org.slf4j.LoggerFactory;
// Spring: plain SQL helper.
import org.springframework.jdbc.core.JdbcTemplate;
// Spring: generic managed bean.
import org.springframework.stereotype.Component;
// Spring: begins, commits and rolls back transactions.
import org.springframework.transaction.PlatformTransactionManager;
// Spring: transaction in code, we choose the lines.
import org.springframework.transaction.support.TransactionTemplate;

// JDK: SQL timestamp type.
import java.sql.Timestamp;
// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;
// JDK: units of time (days, seconds ...).
import java.time.temporal.ChronoUnit;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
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
// Declares the class DemoDataSeeder.
public class DemoDataSeeder {

    // Name of the marker row that records "this seed already ran".
    static final String SEED_NAME = "demo-tasks-v1";

    // Constant log = LoggerFactory.getLogger(DemoDataSeeder.class).
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    // The four demo users. Their ids are fixed in keycloak/northwind-realm.json, so they match the ids in the tokens.
    private static final SeedUser ALICE =
            new SeedUser("a11ce000-0000-4000-8000-000000000001", "alice", "Alice Anderson");
    // Constant BOB = new SeedUser("b0b00000-0000-4000-8000-00000000000....
    private static final SeedUser BOB = new SeedUser("b0b00000-0000-4000-8000-000000000002", "bob", "Bob Brown");
    // Demo user carol (assignee).
    private static final SeedUser CAROL =
            new SeedUser("ca201000-0000-4000-8000-000000000003", "carol", "Carol Clark");
    // Constant DAVE = new SeedUser("da7e0000-0000-4000-8000-00000000000....
    private static final SeedUser DAVE = new SeedUser("da7e0000-0000-4000-8000-000000000004", "dave", "Dave Davis");

    /** Due dates are days from today; creation is days before now. */
    // Each SeedTask: title, description, priority, status, due in N days (negative = already late), assignee,
    // created N days ago. The mix covers every status, priority and the overdue case.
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

    // Plain SQL access: the seeder writes history with past dates, which the normal service methods cannot do.
    private final JdbcTemplate jdbc;
    // Field transaction of type TransactionTemplate.
    private final TransactionTemplate transaction;
    // Field clock of type Clock.
    private final Clock clock;
    // Business time zone, used to compute "today" for the due dates.
    private final ZoneId zone;

    // Constructor: Spring injects the database helper, transaction manager and clock.
    DemoDataSeeder(JdbcTemplate jdbc, PlatformTransactionManager transactionManager, Clock clock,
                   BusinessTimeProperties businessTime) {
        // Stores jdbc in the field jdbc.
        this.jdbc = jdbc;
        // Runs the whole seeding in a single transaction: all rows are written or none.
        this.transaction = new TransactionTemplate(transactionManager);
        // Stores clock in the field clock.
        this.clock = clock;
        // Stores businessTime.timeZone() in the field zone.
        this.zone = businessTime.timeZone();
    }

    /** Loads the demo data unless it was loaded before or tasks already exist. Returns whether it loaded anything. */
    public boolean seed() {
        // execute() returns a Boolean object (possibly null), so compare safely with TRUE.
        return Boolean.TRUE.equals(transaction.execute(status -> seedOnce()));
    }

    // Method: seed once.
    private boolean seedOnce() {
        // Local value now: clock.instant().truncatedTo(ChronoUnit.MILLIS).
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        // Try to insert the marker row. "on conflict do nothing" returns 0 when it already exists, which makes the
        // seed safe even if two instances start at the same time (only one can claim it).
        int claimed = jdbc.update("insert into data_seed (name, applied_at) values (?, ?) on conflict do nothing",
                SEED_NAME, Timestamp.from(now));
        // Someone already seeded: do nothing.
        if (claimed == 0) {
            // Already seeded once: do nothing.
            log.debug("Demo data already loaded once; skipping");
            // Answers false to the caller.
            return false;
        }
        // Never mix demo data with real data: if any task exists, skip (and keep the marker so we never retry).
        Integer existingTasks = jdbc.queryForObject("select count(*) from task", Integer.class);
        // Condition: existingTasks != null && existingTasks > 0.
        if (existingTasks != null && existingTasks > 0) {
            // Real tasks exist, so never overwrite them with demo data.
            log.info("Tasks already exist; demo data not loaded and will not be loaded later");
            // Answers false to the caller.
            return false;
        }
        // The tasks reference users by foreign key, so the four users must exist first.
        for (SeedUser user : List.of(ALICE, BOB, CAROL, DAVE)) {
            // Insert a demo user unless one with that id exists.
            jdbc.update("insert into app_user (id, username, full_name) values (?, ?, ?) on conflict do nothing",
                    user.id(), user.username(), user.fullName());
        }
        // "Today" in the business time zone; due dates are relative to it.
        LocalDate today = LocalDate.ofInstant(now, zone);
        // Remember two task ids so comments can be attached to them below.
        long blockedTaskId = 0;
        // Local value deckTaskId: 0.
        long deckTaskId = 0;
        // Insert every demo task with its history.
        for (SeedTask task : TASKS) {
            // Insert the task with its history and keep its generated id.
            long id = insertTask(task, today, now);
            // Condition: task.status() == TaskStatus.BLOCKED.
            if (task.status() == TaskStatus.BLOCKED) {
                // Remember the blocked task: it gets comments below.
                blockedTaskId = id;
            }
            // Condition: task.status() == TaskStatus.IN_PROGRESS && task.assignee() == BOB.
            if (task.status() == TaskStatus.IN_PROGRESS && task.assignee() == BOB) {
                // Remember the deck task: it gets a comment below.
                deckTaskId = id;
            }
        }
        // Three example comments, written 2 days ago and a few hours apart.
        Instant commentsStart = now.minus(Duration.ofDays(2));
        // Add a demo comment.
        insertComment(blockedTaskId, DAVE, "Waiting for HR to send the new security training material.",
                commentsStart);
        // Add a demo comment.
        insertComment(blockedTaskId, ALICE, "I have asked HR to send it by Friday.",
                commentsStart.plus(Duration.ofHours(3)));
        // Add a demo comment.
        insertComment(deckTaskId, BOB, "Slides 1 to 8 are done; waiting for the sales numbers.",
                commentsStart.plus(Duration.ofHours(5)));
        // Report how many demo tasks were created.
        log.info("Loaded {} demo tasks", TASKS.size());
        // Answers true to the caller.
        return true;
    }

    /** Inserts the task with a history that leads to its status: created as TODO, then moved by its assignee. */
    private long insertTask(SeedTask task, LocalDate today, Instant now) {
        // Creation date in the past.
        Instant createdAt = now.minus(Duration.ofDays(task.createdDaysAgo()));
        // The statuses the task passed through after TODO, so the history leads logically to the current status.
        List<TaskStatus> path = switch (task.status()) {
            // A TODO task has no history beyond creation.
            case TODO -> List.of();
            // Path: TODO then IN_PROGRESS.
            case IN_PROGRESS -> List.of(TaskStatus.IN_PROGRESS);
            // Path: IN_PROGRESS then BLOCKED.
            case BLOCKED -> List.of(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED);
            // Path: IN_PROGRESS then DONE.
            case DONE -> List.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE);
        };
        // Each step took four hours.
        Instant updatedAt = createdAt.plus(Duration.ofHours(4L * path.size()));
        // "returning id" gives back the generated key. version = number of steps keeps it consistent with real use.
        Long id = jdbc.queryForObject("""
                        insert into task (title, description, priority, status, due_date, assignee_id, created_by_id,
                                          created_at, updated_at, version)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        returning id""", Long.class,
                task.title(), task.description(), task.priority().name(), task.status().name(),
                today.plusDays(task.dueInDays()), task.assignee().id(), ALICE.id(), Timestamp.from(createdAt),
                Timestamp.from(updatedAt), path.size());
        // First history row: created as TODO by Alice (the assigner).
        insertHistory(id, null, TaskStatus.TODO, ALICE, createdAt);
        // Local value from: TaskStatus.TODO.
        TaskStatus from = TaskStatus.TODO;
        // One history row per step, done by the assignee.
        for (int step = 0; step < path.size(); step++) {
            // Write one history row, four hours after the previous one.
            insertHistory(id, from, path.get(step), task.assignee(), createdAt.plus(Duration.ofHours(4L * (step + 1))));
            // The next row starts from this status.
            from = path.get(step);
        }
        // Gives the value of id back to the caller.
        return id;
    }

    // Inserts one history row (from == null means the creation entry).
    private void insertHistory(long taskId, TaskStatus from, TaskStatus to, SeedUser by, Instant at) {
        // Insert the task row with plain SQL.
        jdbc.update("""
                        insert into task_status_history (task_id, from_status, to_status, changed_by_id, changed_at)
                        values (?, ?, ?, ?, ?)""",
                taskId, from == null ? null : from.name(), to.name(), by.id(), Timestamp.from(at));
    }

    // Inserts one comment row.
    private void insertComment(long taskId, SeedUser author, String body, Instant at) {
        // Insert one comment row.
        jdbc.update("insert into task_comment (task_id, author_id, body, created_at) values (?, ?, ?, ?)",
                taskId, author.id(), body, Timestamp.from(at));
    }

    // Small data holders used only by this class.
    private record SeedUser(UUID id, String username, String fullName) {

        // Convenience constructor so the constants above can pass the id as text.
        SeedUser(String id, String username, String fullName) {
            // Convenience constructor: accepts the id as text.
            this(UUID.fromString(id), username, fullName);
        }
    }

    // Declares the record SeedTask.
    private record SeedTask(String title, String description, Priority priority, TaskStatus status, int dueInDays,
                            SeedUser assignee, int createdDaysAgo) {
    }
}
