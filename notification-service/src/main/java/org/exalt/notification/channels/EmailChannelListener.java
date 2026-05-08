package org.exalt.notification.channels;

import lombok.extern.slf4j.Slf4j;
import org.exalt.notification.config.RabbitConfig;
import org.exalt.notification.event.AppointmentEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Stand-in for the real email worker. Production would call SendGrid / SES /
 * SMTP here. Keeping it as a logger keeps Phase 4 fully testable end-to-end
 * without external service credentials.
 */
@Component
@Slf4j
public class EmailChannelListener {

    @RabbitListener(queues = RabbitConfig.EMAIL_QUEUE)
    public void onEmail(AppointmentEvent event) {
        log.info("[EMAIL] would send to patientId={} for {} appointmentId={}",
                event.patientId(), event.eventType(), event.appointmentId());
    }
}
