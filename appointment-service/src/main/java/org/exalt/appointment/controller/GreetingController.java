package org.exalt.appointment.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Demonstrates Spring Cloud Config + @RefreshScope.
 * Workflow:
 *   1. config-repo/appointment-service.yml  ->  hospital.greeting: "..."
 *   2. Edit that file in config-repo, rebuild config-server (or use Git).
 *   3. POST /actuator/refresh on this service — the bean is re-created
 *      with the new value. No restart of appointment-service required.
 *
 * Risk of @RefreshScope on a database connection pool: the pool would be
 * destroyed and rebuilt on refresh, dropping in-flight transactions and
 * forcing every component holding a DataSource reference to look it up
 * again. So @RefreshScope on infrastructure beans is dangerous — keep it
 * for application-config values only.
 */
@RestController
@RefreshScope
public class GreetingController {

    @Value("${hospital.greeting:default greeting from local application.yml}")
    private String greeting;

    @GetMapping("/api/greeting")
    public Map<String, String> greeting() {
        return Map.of("greeting", greeting);
    }
}
