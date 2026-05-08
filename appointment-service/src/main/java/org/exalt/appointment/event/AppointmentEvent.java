package org.exalt.appointment.event;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Cross-service event payload. Per the "no shared domain JAR" rule each
 * service that consumes this defines its own copy with the same field names —
 * Jackson maps by name, not by class identity.
 */
public record AppointmentEvent(
        String eventId,
        String eventType,        // BOOKED | CANCELLED | COMPLETED
        Long   appointmentId,
        Long   doctorId,
        Long   patientId,
        LocalDate appointmentDate,
        LocalTime appointmentTime,
        Instant occurredAt) {
}
