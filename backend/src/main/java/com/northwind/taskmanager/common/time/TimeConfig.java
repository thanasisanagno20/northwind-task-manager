// Package of this file: com.northwind.taskmanager.common.time.
package com.northwind.taskmanager.common.time;

// Spring: method result is managed as a bean.
import org.springframework.context.annotation.Bean;
// Spring: class that defines beans.
import org.springframework.context.annotation.Configuration;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;

/** Single source of "now", injected everywhere so tests can pin time instead of racing the wall clock. */
@Configuration(proxyBeanMethods = false)
// Declares the class TimeConfig.
class TimeConfig {

    // The real clock, in UTC. Tests replace this bean with a fixed clock.
    @Bean
    Clock clock() {
        // Gives back Clock.systemUTC().
        return Clock.systemUTC();
    }
}
