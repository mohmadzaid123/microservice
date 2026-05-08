package org.exalt.notification.stream;

import org.exalt.notification.event.AppointmentEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Sinks;

@Configuration
public class AppointmentEventStream {

    /**
     * Hot multicast sink. The Kafka listener emits into it, the SSE endpoint
     * subscribes to it. onBackpressureBuffer keeps recent events around if
     * a slow consumer is connected.
     */
    @Bean
    public Sinks.Many<AppointmentEvent> appointmentEventSink() {
        return Sinks.many().multicast().onBackpressureBuffer();
    }
}
