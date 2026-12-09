package com.northwind.taskmanager.common.time;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.ZoneId;

/**
 * @param timeZone zone in which "today" is decided for due dates; the team works in Greece (A-01)
 */
// Reads "app.time-zone"; when it is absent the default Europe/Athens applies.
@ConfigurationProperties("app")
public record BusinessTimeProperties(@DefaultValue("Europe/Athens") ZoneId timeZone) {
}
