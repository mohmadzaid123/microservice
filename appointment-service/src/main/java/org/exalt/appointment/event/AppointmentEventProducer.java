package org.exalt.appointment.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.appointment.entity.Appointment;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentEventProducer {

    public static final String TOPIC_BOOKED    = "appointment.booked";
    public static final String TOPIC_CANCELLED = "appointment.cancelled";
    public static final String TOPIC_COMPLETED = "appointment.completed";

    private final KafkaTemplate<String, AppointmentEvent> kafkaTemplate;

    public void publishBooked(Appointment a)    { publish(TOPIC_BOOKED,    "BOOKED",    a); }
    public void publishCancelled(Appointment a) { publish(TOPIC_CANCELLED, "CANCELLED", a); }
    public void publishCompleted(Appointment a) { publish(TOPIC_COMPLETED, "COMPLETED", a); }

    private void publish(String topic, String type, Appointment a) {
        AppointmentEvent event = new AppointmentEvent(
                UUID.randomUUID().toString(),
                type,
                a.getId(),
                a.getDoctorId(),
                a.getPatientId(),
                a.getAppointmentDate(),
                a.getAppointmentTime(),
                Instant.now());
        // Key by appointmentId so all events for the same appointment land on
        // the same partition and are processed in order by a single consumer.
        kafkaTemplate.send(topic, String.valueOf(a.getId()), event);
        log.info("published {} appointmentId={}", type, a.getId());
    }
}
