package com.northwind.taskmanager.common.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Single source of "now", injected everywhere so tests can pin time instead of racing the wall clock. */
@Configuration(proxyBeanMethods = false)
class TimeConfig {

    // The real clock, in UTC. Tests replace this bean with a fixed clock.
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
