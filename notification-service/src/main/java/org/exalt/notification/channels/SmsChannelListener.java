package org.exalt.notification.channels;

import lombok.extern.slf4j.Slf4j;
import org.exalt.notification.config.RabbitConfig;
import org.exalt.notification.event.AppointmentEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class SmsChannelListener {

    @RabbitListener(queues = RabbitConfig.SMS_QUEUE)
    public void onSms(AppointmentEvent event) {
        log.info("[SMS] would send to patientId={} for {} appointmentId={}",
                event.patientId(), event.eventType(), event.appointmentId());
    }
}
