// Package of this file: com.northwind.taskmanager.seed.
package com.northwind.taskmanager.seed;

// Imports: demo users, the test container config, Spring test annotations and matchers.
import com.northwind.taskmanager.support.TestUser;
// Our own class TestcontainersConfiguration (package support).
import com.northwind.taskmanager.support.TestcontainersConfiguration;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: inject a bean here.
import org.springframework.beans.factory.annotation.Autowired;
// Spring Boot test: provides MockMvc for HTTP-level tests.
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
// Spring Boot test: starts the full application context.
import org.springframework.boot.test.context.SpringBootTest;
// Spring: pull another configuration class in.
import org.springframework.context.annotation.Import;
// Spring: plain SQL helper.
import org.springframework.jdbc.core.JdbcTemplate;
// Spring test: calls controllers without a real server.
import org.springframework.test.web.servlet.MockMvc;

// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// Hamcrest: contains these items in any order.
import static org.hamcrest.Matchers.containsInAnyOrder;
// Hamcrest: collection has this item.
import static org.hamcrest.Matchers.hasItem;
// Hamcrest: collection has this size.
import static org.hamcrest.Matchers.hasSize;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the application with the seed enabled on an empty database (its own container, so the shared test database
 * is not affected). The tests never delete data, so they hold in any order.
 */
// This test does NOT extend the shared base: it starts its own application with the seed switched ON.
@SpringBootTest(properties = "app.seed.enabled=true")
// Provides MockMvc so the test can call the API without a network.
@AutoConfigureMockMvc
// Pulls in extra test configuration: TestcontainersConfiguration.class.
@Import(TestcontainersConfiguration.class)
// Tests the optional demo-data loader.
class DemoDataSeedIntegrationTest {

    // Spring injects the matching bean here.
    @Autowired
    // Field mockMvc of type MockMvc.
    private MockMvc mockMvc;

    // Spring injects the matching bean here.
    @Autowired
    // Field jdbc of type JdbcTemplate.
    private JdbcTemplate jdbc;

    // Spring injects the matching bean here.
    @Autowired
    // The component that loads the demo data.
    private DemoDataSeeder seeder;

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-15: the first start loads demo tasks covering every status, with history and comments
    @DisplayName("A-15: the first start loads demo tasks covering every status, with history and comments")
    // After startup: marker row, 9 tasks covering all 4 statuses, every task has a creation history line, and the latest history line matches the status.
    void firstStartLoadsDemoData() throws Exception {
        // Checks that count("select count(*) from data_seed w... equals 1.
        assertThat(count("select count(*) from data_seed where name = 'demo-tasks-v1'")).isEqualTo(1);
        // Checks that count("select count(*) from task") equals 9.
        assertThat(count("select count(*) from task")).isEqualTo(9);
        // Checks that count("select count(distinct status) fr... equals 4.
        assertThat(count("select count(distinct status) from task")).isEqualTo(4);
        // Assertion: assertThat(count("select count(*) from task t where not exists "
        assertThat(count("select count(*) from task t where not exists "
                + "(select 1 from task_status_history h where h.task_id = t.id and h.from_status is null)")).isZero();
        // Assertion: assertThat(count("select count(*) from task t where t.status <> (select h.to_st...
        assertThat(count("select count(*) from task t where t.status <> (select h.to_status from task_status_history h "
                + "where h.task_id = t.id order by h.changed_at desc, h.id desc limit 1)")).isZero();
        // 3 comments and 4 users; then check what each role sees through the API.
        assertThat(count("select count(*) from task_comment")).isEqualTo(3);
        // Checks that count("select count(*) from app_user") equals 4.
        assertThat(count("select count(*) from app_user")).isEqualTo(4);

        // Alice (assigner) sees all 9 tasks; exactly two are overdue and a DONE task is never overdue.
        mockMvc.perform(get("/api/tasks").with(TestUser.ALICE.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(9)))
                .andExpect(jsonPath("$[?(@.overdue == true)].title", containsInAnyOrder(
                        "Renew the SSL certificate for the intranet", "Prepare the Q4 sprint review deck")))
                .andExpect(jsonPath("$[?(@.status == 'DONE' && @.overdue == false)].title",
                        hasItem("Fix broken links in the customer FAQ")));
        // Bob (assignee) sees only his 3.
        mockMvc.perform(get("/api/tasks").with(TestUser.BOB.token()))
                .andExpect(jsonPath("$", hasSize(3)));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-15: due dates are relative to today in the business zone
    @DisplayName("A-15: due dates are relative to today in the business zone")
    // Seed due dates are computed from today's date in Athens, so the data always looks current.
    void dueDatesAreRelativeToToday() {
        // Local value today: LocalDate.now(ZoneId.of("Europe/Athens")).
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Athens"));

        // Assertion: assertThat(jdbc.queryForObject("select due_date from task where title = 'Order ...
        assertThat(jdbc.queryForObject("select due_date from task where title = 'Order replacement laptop batteries'",
                LocalDate.class)).isEqualTo(today);
        // Assertion: assertThat(jdbc.queryForObject("select due_date from task where title = 'Fix br...
        assertThat(jdbc.queryForObject("select due_date from task where title = 'Fix broken links in the customer FAQ'",
                LocalDate.class)).isEqualTo(today.minusDays(5));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-15: the seed runs once and never loads over existing tasks, even without its marker
    @DisplayName("A-15: the seed runs once and never loads over existing tasks, even without its marker")
    // Running the seeder again does nothing. Even if the marker row is deleted, existing tasks block a second load.
    void seedRunsOnceAndNeverTouchesExistingData() {
        // Checks that seeder.seed() is false.
        assertThat(seeder.seed()).isFalse();

        // Run SQL directly on the test database: delete from data_seed....
        jdbc.update("delete from data_seed");
        // Checks that seeder.seed() is false.
        assertThat(seeder.seed()).isFalse();

        // Checks that count("select count(*) from task") equals 9.
        assertThat(count("select count(*) from task")).isEqualTo(9);
        // Checks that count("select count(*) from data_seed") equals 1.
        assertThat(count("select count(*) from data_seed")).isEqualTo(1);
    }

    // Helper: run a count query.
    private int count(String sql) {
        // Gives back jdbc.queryForObject(sql, Integer.class).
        return jdbc.queryForObject(sql, Integer.class);
    }
}
