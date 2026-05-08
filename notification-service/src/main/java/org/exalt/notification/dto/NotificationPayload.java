package org.exalt.notification.dto;

public record NotificationPayload(
        Long   appointmentId,
        String message,
        Long   patientId,
        Long   doctorId,
        String channel) {
}
