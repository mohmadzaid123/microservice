package org.exalt.notification.service;

import org.exalt.notification.dto.NotificationPayload;
import org.exalt.notification.event.AppointmentEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Service-layer reactive tests with StepVerifier.
 * Each test exercises one of the required Reactor operators end-to-end.
 */
class NotificationServiceTest {

    private Sinks.Many<AppointmentEvent> sink;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        sink = Sinks.many().multicast().onBackpressureBuffer();
        service = new NotificationService(sink);
    }

    private AppointmentEvent event(String type, Long id) {
        return new AppointmentEvent(
                UUID.randomUUID().toString(), type, id, 1L, 2L,
                LocalDate.of(2026, 6, 1), LocalTime.NOON, Instant.now());
    }

    @Test
    void toPayload_buildsExpectedFields_andRoutesEmail() {
        // helper makes doctorId=1, patientId=2 (record field order is doctor then patient).
        AppointmentEvent e = event("BOOKED", 42L);

        StepVerifier.create(service.toPayload(e))
                .assertNext(payload -> {
                    assertThat(payload.appointmentId()).isEqualTo(42L);
                    assertThat(payload.doctorId()).isEqualTo(1L);
                    assertThat(payload.patientId()).isEqualTo(2L);
                    assertThat(payload.channel()).isEqualTo("EMAIL");
                    assertThat(payload.message())
                            .contains("PATIENT#2")
                            .contains("DOCTOR#1")
                            .contains("BOOKED");
                })
                .verifyComplete();
    }

    @Test
    void toPayload_routes_URGENT_to_SMS() {
        StepVerifier.create(service.toPayload(event("URGENT", 99L)))
                .assertNext(p -> assertThat(p.channel()).isEqualTo("SMS"))
                .verifyComplete();
    }

    @Test
    void stream_emits_events_pushed_into_sink() {
        // delayElements adds 500ms between emissions — give StepVerifier room.
        StepVerifier.create(service.stream(null).take(2))
                .then(() -> sink.tryEmitNext(event("BOOKED", 1L)))
                .then(() -> sink.tryEmitNext(event("CANCELLED", 2L)))
                .expectNextMatches(e -> e.appointmentId().equals(1L))
                .expectNextMatches(e -> e.appointmentId().equals(2L))
                .verifyComplete();
    }

    @Test
    void stream_filter_only_emits_requested_eventType() {
        StepVerifier.create(service.stream("CANCELLED").take(1))
                .then(() -> sink.tryEmitNext(event("BOOKED", 1L)))     // dropped by filter()
                .then(() -> sink.tryEmitNext(event("CANCELLED", 2L)))  // passes
                .expectNextMatches(e -> "CANCELLED".equals(e.eventType()))
                .verifyComplete();
    }

    @Test
    void snapshot_collects_a_bounded_list() {
        StepVerifier.create(service.snapshot(2))
                .then(() -> sink.tryEmitNext(event("BOOKED", 1L)))
                .then(() -> sink.tryEmitNext(event("BOOKED", 2L)))
                .assertNext(list -> assertThat(list).hasSize(2))
                .verifyComplete();
    }

    @Test
    void stream_supports_long_running_subscription() {
        // Sanity check that the sink stays open for backpressure-buffered consumers.
        StepVerifier.create(service.stream(null).take(1))
                .then(() -> sink.tryEmitNext(event("BOOKED", 7L)))
                .expectNextCount(1)
                .verifyComplete();
    }

    @SuppressWarnings("unused") // referenced for future virtual-time tests
    private static Duration justOver(Duration d) { return d.plusMillis(50); }
}
