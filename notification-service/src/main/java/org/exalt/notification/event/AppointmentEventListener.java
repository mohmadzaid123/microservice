package org.exalt.notification.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Sinks;

@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentEventListener {

    private final Sinks.Many<AppointmentEvent> sink;

    @KafkaListener(
            topics = {"appointment.booked", "appointment.cancelled"},
            groupId = "notification-group")
    public void onAppointmentEvent(AppointmentEvent event) {
        log.info("notification: {} appointmentId={}", event.eventType(), event.appointmentId());
        // Push into the hot sink so any browser tab subscribed to the SSE
        // endpoint receives the event live (Phase 5.4).
        sink.tryEmitNext(event);
    }
}
