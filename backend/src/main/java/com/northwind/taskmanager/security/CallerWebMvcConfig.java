package com.northwind.taskmanager.security;

// Declares that this class holds bean definitions / configuration.
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
// Hook interface to customise Spring MVC without replacing its defaults.
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

// Registers CallerArgumentResolver so every controller can simply write "Caller caller" as a parameter.
@Configuration(proxyBeanMethods = false)
class CallerWebMvcConfig implements WebMvcConfigurer {

    // Spring MVC calls this at startup and lets us add our own parameter resolvers to the built-in ones.
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CallerArgumentResolver());
    }
}
