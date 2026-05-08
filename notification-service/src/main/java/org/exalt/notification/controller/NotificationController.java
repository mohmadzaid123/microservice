package org.exalt.notification.controller;

import lombok.RequiredArgsConstructor;
import org.exalt.notification.dto.NotificationPayload;
import org.exalt.notification.event.AppointmentEvent;
import org.exalt.notification.service.NotificationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Thin reactive controller — all logic lives in NotificationService so it
 * can be tested with StepVerifier independent of HTTP.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/health")
    public Mono<Map<String, String>> health() {
        return Mono.just(Map.of("status", "UP", "service", "notification-service"));
    }

    @GetMapping(value = "/stream/appointments", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AppointmentEvent> stream(@RequestParam(required = false) String eventType) {
        return notificationService.stream(eventType);
    }

    @GetMapping("/demo")
    public Mono<NotificationPayload> demo() {
        AppointmentEvent sample = new AppointmentEvent(
                UUID.randomUUID().toString(), "BOOKED",
                42L, 1L, 7L,
                LocalDate.now(), LocalTime.NOON, Instant.now());
        return notificationService.toPayload(sample);
    }

    @GetMapping("/recent")
    public Mono<List<AppointmentEvent>> recent() {
        return notificationService.snapshot(10);
    }
}
