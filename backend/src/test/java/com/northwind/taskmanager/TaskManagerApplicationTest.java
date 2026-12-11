// Package of this file: com.northwind.taskmanager.
package com.northwind.taskmanager;

// Test imports: our shared test base class, Flyway (database migrations), JUnit and AssertJ.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Flyway: runs the SQL migration files against the database.
import org.flywaydb.core.Flyway;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: inject a bean here.
import org.springframework.beans.factory.annotation.Autowired;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;

// A smoke test: if the whole application (security, JPA, Flyway, Keycloak client) can start against a real
// PostgreSQL, the wiring is correct. It extends the shared base class that provides the database.
class TaskManagerApplicationTest extends AbstractIntegrationTest {

    // Spring injects the Flyway instance that ran the migrations at startup.
    @Autowired
    // Field flyway of type Flyway.
    private Flyway flyway;

    // @Test marks a test method; @DisplayName is the readable name (with the requirement ids it covers).
    @Test
    // Readable test name in reports: NFR-02/NFR-03: application context starts against PostgreSQL with Flyway enabled
    @DisplayName("NFR-02/NFR-03: application context starts against PostgreSQL with Flyway enabled")
    void contextLoadsWithFlyway() {
        // Reaching this line already means the context started; the assertion just uses the bean.
        assertThat(flyway.info()).isNotNull();
    }
}
