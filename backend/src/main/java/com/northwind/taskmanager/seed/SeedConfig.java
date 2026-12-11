// Package of this file: com.northwind.taskmanager.seed.
package com.northwind.taskmanager.seed;

// A runner is executed once, right after the application has started.
import org.springframework.boot.ApplicationRunner;
// Creates the bean only when a property has a given value.
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
// Spring: method result is managed as a bean.
import org.springframework.context.annotation.Bean;
// Spring: class that defines beans.
import org.springframework.context.annotation.Configuration;

/**
 * Loads the demo data at startup only when {@code app.seed.enabled=true} (env {@code APP_SEED_ENABLED}). It is off
 * unless switched on explicitly, so a production start can never create demo tasks by accident; the demo compose
 * stack turns it on.
 */
@Configuration(proxyBeanMethods = false)
// Declares the class SeedConfig.
class SeedConfig {

    // The runner bean exists only if app.seed.enabled is "true". A missing property now means "off" (safe default).
    @Bean
    // Only active when the setting is on: prefix = "app.seed", name = "enabled", havingValue = "true".
    @ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true")
    ApplicationRunner demoDataRunner(DemoDataSeeder seeder) {
        // The lambda is what runs at startup: it simply asks the seeder to load the data.
        return arguments -> seeder.seed();
    }
}
