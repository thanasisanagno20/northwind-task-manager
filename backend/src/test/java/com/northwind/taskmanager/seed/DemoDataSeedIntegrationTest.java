package com.northwind.taskmanager.seed;

// Imports: demo users, the test container config, Spring test annotations and matchers.
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.support.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the application with the seed enabled on an empty database (its own container, so the shared test database
 * is not affected). The tests never delete data, so they hold in any order.
 */
// This test does NOT extend the shared base: it starts its own application with the seed switched ON.
@SpringBootTest(properties = "app.seed.enabled=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
// Tests the optional demo-data loader.
class DemoDataSeedIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    // The component that loads the demo data.
    private DemoDataSeeder seeder;

    @Test
    @DisplayName("A-15: the first start loads demo tasks covering every status, with history and comments")
    // After startup: marker row, 9 tasks covering all 4 statuses, every task has a creation history line, and the latest history line matches the status.
    void firstStartLoadsDemoData() throws Exception {
        assertThat(count("select count(*) from data_seed where name = 'demo-tasks-v1'")).isEqualTo(1);
        assertThat(count("select count(*) from task")).isEqualTo(9);
        assertThat(count("select count(distinct status) from task")).isEqualTo(4);
        assertThat(count("select count(*) from task t where not exists "
                + "(select 1 from task_status_history h where h.task_id = t.id and h.from_status is null)")).isZero();
        assertThat(count("select count(*) from task t where t.status <> (select h.to_status from task_status_history h "
                + "where h.task_id = t.id order by h.changed_at desc, h.id desc limit 1)")).isZero();
        // 3 comments and 4 users; then check what each role sees through the API.
        assertThat(count("select count(*) from task_comment")).isEqualTo(3);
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

    @Test
    @DisplayName("A-15: due dates are relative to today in the business zone")
    // Seed due dates are computed from today's date in Athens, so the data always looks current.
    void dueDatesAreRelativeToToday() {
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Athens"));

        assertThat(jdbc.queryForObject("select due_date from task where title = 'Order replacement laptop batteries'",
                LocalDate.class)).isEqualTo(today);
        assertThat(jdbc.queryForObject("select due_date from task where title = 'Fix broken links in the customer FAQ'",
                LocalDate.class)).isEqualTo(today.minusDays(5));
    }

    @Test
    @DisplayName("A-15: the seed runs once and never loads over existing tasks, even without its marker")
    // Running the seeder again does nothing. Even if the marker row is deleted, existing tasks block a second load.
    void seedRunsOnceAndNeverTouchesExistingData() {
        assertThat(seeder.seed()).isFalse();

        jdbc.update("delete from data_seed");
        assertThat(seeder.seed()).isFalse();

        assertThat(count("select count(*) from task")).isEqualTo(9);
        assertThat(count("select count(*) from data_seed")).isEqualTo(1);
    }

    // Helper: run a count query.
    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
