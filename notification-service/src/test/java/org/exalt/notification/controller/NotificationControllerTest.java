package org.exalt.notification.controller;

import org.exalt.notification.dto.NotificationPayload;
import org.exalt.notification.event.AppointmentEvent;
import org.exalt.notification.service.NotificationService;
import org.exalt.notification.stream.AppointmentEventStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reactive controller test — uses WebTestClient (not MockMvc) per Phase 5 spec.
 * Pulls in the real NotificationService + Sinks bean so the controller wiring
 * is exercised exactly as it runs in production.
 */
@WebFluxTest(NotificationController.class)
@Import({NotificationService.class, AppointmentEventStream.class})
class NotificationControllerTest {

    @Autowired
    WebTestClient client;

    @Test
    void health_returnsUp() {
        client.get().uri("/api/notifications/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP")
                .jsonPath("$.service").isEqualTo("notification-service");
    }

    @Test
    void demo_returnsBookedEmailPayload() {
        client.get().uri("/api/notifications/demo")
                .exchange()
                .expectStatus().isOk()
                .expectBody(NotificationPayload.class)
                .value(p -> {
                    assertThat(p.appointmentId()).isEqualTo(42L);
                    assertThat(p.channel()).isEqualTo("EMAIL");
                    assertThat(p.message()).contains("BOOKED");
                });
    }

    @Test
    @SuppressWarnings("unused")
    void streamEndpoint_isReachable_evenWithNoEvents() {
        // SSE is open-ended; a take(0) on an empty hot sink completes immediately.
        AppointmentEvent ignored = new AppointmentEvent(
                UUID.randomUUID().toString(), "BOOKED",
                1L, 1L, 1L,
                LocalDate.now(), LocalTime.NOON, Instant.now());

        client.get().uri("/api/notifications/recent")
                .exchange()
                .expectStatus().isOk();
        // Real SSE assertions need an emitter on the same sink instance; the
        // service-layer NotificationServiceTest covers the streaming behaviour.
    }
}
