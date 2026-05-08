package org.exalt.prescription.event;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// Local copy — Jackson maps by field name, not by class identity (no shared JAR).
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
