package org.exalt.notification.channels;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.notification.config.RabbitConfig;
import org.exalt.notification.event.AppointmentEvent;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.stereotype.Component;

/**
 * Picks a routing key per event type and publishes to the topic exchange.
 * The exchange's bindings deliver the message to the right channel queue.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationRouter {

    private final AmqpTemplate amqpTemplate;

    public void route(AppointmentEvent event) {
        String routingKey = pickRoutingKey(event);
        amqpTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey, event);
        log.info("routed {} -> {}", event.eventType(), routingKey);
    }

    private String pickRoutingKey(AppointmentEvent event) {
        // BOOKED / CANCELLED notifications go via email; future "urgent"
        // event types would route to notification.sms.urgent.
        return switch (event.eventType()) {
            case "BOOKED"     -> "notification.email.appointment";
            case "CANCELLED"  -> "notification.email.appointment";
            case "COMPLETED"  -> "notification.email.prescription";
            default           -> "notification.email.misc";
        };
    }
}
