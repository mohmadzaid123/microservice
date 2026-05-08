package org.exalt.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.notification.dto.NotificationPayload;
import org.exalt.notification.event.AppointmentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;

/**
 * Reactive service layer. Each method covers one or more required Reactor
 * operators; comments call out which operator is doing what so reviewers
 * (and the spec checklist) can match them up.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final Sinks.Many<AppointmentEvent> sink;

    /**
     * Live event stream for the SSE endpoint.
     *  - filter():        drop events the client doesn't care about
     *  - doOnNext():      side-effect log per emission
     *  - delayElements(): rate-limit the stream to 1 per 500ms
     */
    public Flux<AppointmentEvent> stream(String filterType) {
        return sink.asFlux()
                .filter(e -> filterType == null || filterType.equalsIgnoreCase(e.eventType()))
                .doOnNext(e -> log.debug("SSE -> {}", e.eventType()))
                .delayElements(Duration.ofMillis(500));
    }

    /**
     * Build a notification payload from an event. Demonstrates the
     * "synchronous + async transform + parallel combine + error fallback +
     * retry" pipeline a real notification handler would have when calling
     * out to enrichment services (patient-service, doctor-service).
     *
     *  - map():            uppercase the synthesised parts (sync transform)
     *  - zipWith():        combine patient + doctor parts in parallel
     *  - flatMap():        async transform of the tuple into a payload
     *  - onErrorResume():  fall back to a generic payload on failure
     *  - retry(2):         retry the upstream up to 2 times
     */
    public Mono<NotificationPayload> toPayload(AppointmentEvent event) {
        Mono<String> patientPart = Mono.just("patient#" + event.patientId()).map(String::toUpperCase);
        Mono<String> doctorPart  = Mono.just("doctor#"  + event.doctorId()).map(String::toUpperCase);

        return patientPart
                .zipWith(doctorPart)
                .flatMap(tuple -> Mono.just(new NotificationPayload(
                        event.appointmentId(),
                        tuple.getT1() + " — " + tuple.getT2() + " — " + event.eventType(),
                        event.patientId(),
                        event.doctorId(),
                        "URGENT".equals(event.eventType()) ? "SMS" : "EMAIL")))
                .onErrorResume(ex -> Mono.just(new NotificationPayload(
                        event.appointmentId(),
                        "fallback (" + ex.getMessage() + ")",
                        null, null, "EMAIL")))
                .retry(2);
    }

    /**
     * Snapshot of the next N events.
     *  - take(n):       limit the Flux
     *  - collectList(): Flux -> Mono<List>
     */
    public Mono<List<AppointmentEvent>> snapshot(int limit) {
        // .take(Duration) bounds the wait — without it, a hot sink with no
        // emissions would never complete and the endpoint would hang forever.
        return sink.asFlux()
                .take(limit)
                .take(Duration.ofMillis(200))
                .collectList();
    }
}
