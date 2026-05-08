package org.exalt.notification.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.notification.event.AppointmentEvent;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.Map;

/**
 * Phase 5: reactive controller demonstrating the required Reactor operators.
 * Each operator below is annotated with what it does, per the spec checklist.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationController {

    private final Sinks.Many<AppointmentEvent> sink;

    /**
     * SSE endpoint fed by the Kafka listener.
     *  - asFlux():            expose the hot sink as a Flux
     *  - filter():            drop events the client doesn't want
     *  - delayElements():     throttle to 1 per 500ms (rate-limit the SSE stream)
     *  - doOnNext():          side-effect log per emission
     */
    @GetMapping(value = "/stream/appointments", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AppointmentEvent> stream(@RequestParam(required = false) String eventType) {
        return sink.asFlux()
                .filter(e -> eventType == null || eventType.equalsIgnoreCase(e.eventType()))
                .delayElements(Duration.ofMillis(500))
                .doOnNext(e -> log.debug("SSE -> {}", e.eventType()));
    }

    /**
     * Demonstrates: map + flatMap + zip + onErrorResume + retry + collectList.
     * Returns a synthesised JSON document built from a few operators applied
     * to a single source Mono — simulates "fetch patient + doctor in parallel
     * and combine into one notification payload" without a real downstream.
     */
    @GetMapping("/demo")
    public Mono<Map<String, Object>> demo() {
        Mono<String> patientName = Mono.just("Jane Doe")
                .map(String::toUpperCase);                    // map(): synchronous transform
        Mono<String> doctorName  = Mono.just("Dr. House")
                .map(String::toUpperCase);

        return patientName
                .zipWith(doctorName)                          // zipWith(): combine two Monos in parallel
                .flatMap(tuple -> Mono.just(Map.<String, Object>of(  // flatMap(): async transform
                        "patient", tuple.getT1(),
                        "doctor",  tuple.getT2())))
                .onErrorResume(ex -> Mono.just(Map.of("error", ex.getMessage())))   // onErrorResume(): fallback on error
                .retry(2);                                    // retry(): retry the upstream up to 2 times
    }

    /**
     * collectList(): Flux -> Mono<List>. Useful for "give me a snapshot"
     * endpoints next to a streaming endpoint.
     */
    @GetMapping("/recent")
    public Mono<java.util.List<AppointmentEvent>> recent() {
        return sink.asFlux().take(10).collectList();
    }
}
