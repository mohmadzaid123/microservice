package org.exalt.prescription.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class DltListener {

    /**
     * Last-resort observer for events that failed 3 times. In a real system
     * this is where you wire alerts (PagerDuty, Slack) and write the failure
     * to an audit table for human review.
     */
    @KafkaListener(topics = "appointment.completed.DLT", groupId = "prescription-dlt-group")
    public void onDeadLetter(Object event) {
        log.error("DLT [appointment.completed]: {}", event);
    }
}
