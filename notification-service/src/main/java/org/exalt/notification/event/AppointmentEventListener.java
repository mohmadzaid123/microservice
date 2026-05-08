package org.exalt.notification.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.notification.channels.NotificationRouter;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Sinks;

/**
 * Single Kafka entry point that fans out to:
 *   1. The hot Sinks.Many feeding the SSE stream (Phase 5).
 *   2. The RabbitMQ topic exchange routing to email / SMS queues (Phase 4.4).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentEventListener {

    private final Sinks.Many<AppointmentEvent> sink;
    private final NotificationRouter router;

    @KafkaListener(
            topics = {"appointment.booked", "appointment.cancelled"},
            groupId = "notification-group")
    public void onAppointmentEvent(AppointmentEvent event) {
        log.info("kafka -> notification: {} appointmentId={}",
                event.eventType(), event.appointmentId());
        sink.tryEmitNext(event);
        router.route(event);
    }
}
