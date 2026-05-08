package org.exalt.prescription.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.prescription.document.Prescription;
import org.exalt.prescription.repository.PrescriptionRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentEventListener {

    private final PrescriptionRepository prescriptionRepository;

    /**
     * When an appointment completes, prepare a blank prescription skeleton
     * the doctor can fill in. Idempotent: skip if a prescription for the
     * appointment already exists (Kafka guarantees at-least-once).
     */
    @KafkaListener(topics = "appointment.completed", groupId = "prescription-group")
    public void onAppointmentCompleted(AppointmentEvent event) {
        log.info("received completed event appointmentId={}", event.appointmentId());

        List<Prescription> existing = prescriptionRepository.findByAppointmentId(event.appointmentId());
        if (!existing.isEmpty()) {
            log.info("skeleton already exists for appointmentId={}, skipping", event.appointmentId());
            return;
        }

        Prescription skeleton = Prescription.builder()
                .appointmentId(event.appointmentId())
                .patientId(event.patientId())
                .doctorId(event.doctorId())
                .issuedDate(LocalDate.now())
                .build();
        prescriptionRepository.save(skeleton);
        log.info("created prescription skeleton for appointmentId={}", event.appointmentId());
    }
}
