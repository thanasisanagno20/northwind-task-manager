package com.northwind.taskmanager.support;

// Imports: Spring Boot test config and the Testcontainers PostgreSQL support.
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL for integration tests, same major version as docker-compose, so Flyway migrations, check
 * constraints and native upserts are exercised exactly as in production.
 */
// A configuration used only in tests. proxyBeanMethods=false is a small startup optimisation.
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    // A Spring-managed object: a PostgreSQL Docker container started automatically for the tests.
    @Bean
    // Spring Boot reads the container's address and credentials and configures the datasource for us.
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        // The exact image version used by docker-compose, so tests behave like production.
        return new PostgreSQLContainer<>(DockerImageName.parse("postgres:17.12-alpine"));
    }
}
