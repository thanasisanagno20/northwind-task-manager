package com.northwind.taskmanager;

import com.northwind.taskmanager.support.AbstractIntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class TaskManagerApplicationTest extends AbstractIntegrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    @DisplayName("NFR-02/NFR-03: application context starts against PostgreSQL with Flyway enabled")
    void contextLoadsWithFlyway() {
        assertThat(flyway.info()).isNotNull();
    }
}
