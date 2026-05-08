package org.exalt.notification.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class DltListener {

    @KafkaListener(
            topics = {"appointment.booked.DLT", "appointment.cancelled.DLT"},
            groupId = "notification-dlt-group")
    public void onDeadLetter(Object event) {
        log.error("DLT received in notification-service: {}", event);
    }
}
