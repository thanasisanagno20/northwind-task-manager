// Package of this file: com.northwind.taskmanager.
package com.northwind.taskmanager;

// Spring Boot: starts the application.
import org.springframework.boot.SpringApplication;
// One annotation that switches on component scanning, auto-configuration and this class as a configuration.
import org.springframework.boot.autoconfigure.SpringBootApplication;
// Finds all @ConfigurationProperties records in this package tree (SecurityProperties, KeycloakAdminProperties, ...).
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// Everything under com.northwind.taskmanager is scanned automatically because this class sits at the root package.
@SpringBootApplication
// Finds settings classes automatically.
@ConfigurationPropertiesScan
// Declares the class TaskManagerApplication.
public class TaskManagerApplication {

    // The entry point: starts Spring, the embedded Tomcat server and every bean.
    public static void main(String[] args) {
        // Starts Spring Boot: creates the beans, runs the Flyway migrations and opens port 8081.
        SpringApplication.run(TaskManagerApplication.class, args);
    }
}
