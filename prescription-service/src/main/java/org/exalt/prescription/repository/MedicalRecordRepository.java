package org.exalt.prescription.repository;

import org.exalt.prescription.document.MedicalRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;

public interface MedicalRecordRepository extends MongoRepository<MedicalRecord, String> {
    List<MedicalRecord> findByPatientId(Long patientId);
    List<MedicalRecord> findByPatientIdAndRecordDateBetween(Long patientId, LocalDate start, LocalDate end);
    List<MedicalRecord> findByPatientIdAndRecordType(Long patientId, String recordType);
}
