package org.exalt.notification.event;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// Local copy — no shared JAR; Jackson binds by field name.
public record AppointmentEvent(
        String eventId,
        String eventType,
        Long   appointmentId,
        Long   doctorId,
        Long   patientId,
        LocalDate appointmentDate,
        LocalTime appointmentTime,
        Instant occurredAt) {
}
