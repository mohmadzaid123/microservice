package org.exalt.prescription.repository;

import org.exalt.prescription.document.Prescription;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;

public interface PrescriptionRepository extends MongoRepository<Prescription, String> {
    List<Prescription> findByPatientId(Long patientId);
    List<Prescription> findByDoctorId(Long doctorId);
    List<Prescription> findByAppointmentId(Long appointmentId);
    List<Prescription> findByPatientIdAndIssuedDateBetween(Long patientId, LocalDate start, LocalDate end);
}
