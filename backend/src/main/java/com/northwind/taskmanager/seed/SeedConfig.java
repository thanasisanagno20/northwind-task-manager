package com.northwind.taskmanager.seed;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Loads the demo data at startup unless {@code app.seed.enabled=false} (env {@code APP_SEED_ENABLED}). */
@Configuration(proxyBeanMethods = false)
class SeedConfig {

    @Bean
    @ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
    ApplicationRunner demoDataRunner(DemoDataSeeder seeder) {
        return arguments -> seeder.seed();
    }
}
