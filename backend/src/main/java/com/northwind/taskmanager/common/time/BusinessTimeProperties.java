// Package of this file: com.northwind.taskmanager.common.time.
package com.northwind.taskmanager.common.time;

// Spring Boot: binds settings from application.yml to a class.
import org.springframework.boot.context.properties.ConfigurationProperties;
// Spring Boot: default for a missing setting.
import org.springframework.boot.context.properties.bind.DefaultValue;

// JDK: a time zone such as Europe/Athens.
import java.time.ZoneId;

/**
 * @param timeZone zone in which "today" is decided for due dates; the team works in Greece (A-01)
 */
// Reads "app.time-zone"; when it is absent the default Europe/Athens applies.
@ConfigurationProperties("app")
// Declares the record BusinessTimeProperties.
public record BusinessTimeProperties(@DefaultValue("Europe/Athens") ZoneId timeZone) {
}
