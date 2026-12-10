// Package of this file: com.northwind.taskmanager.support.
package com.northwind.taskmanager.support;

// Imports: Spring Boot test config and the Testcontainers PostgreSQL support.
import org.springframework.boot.test.context.TestConfiguration;
// Testcontainers: wires the container into the datasource automatically.
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
// Spring: method result is managed as a bean.
import org.springframework.context.annotation.Bean;
// Testcontainers: a real PostgreSQL in Docker for tests.
import org.testcontainers.containers.PostgreSQLContainer;
// Testcontainers: names the Docker image to start.
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL for integration tests, same major version as docker-compose, so Flyway migrations, check
 * constraints and native upserts are exercised exactly as in production.
 */
// A configuration used only in tests. proxyBeanMethods=false is a small startup optimisation.
@TestConfiguration(proxyBeanMethods = false)
// Declares the class TestcontainersConfiguration.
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
