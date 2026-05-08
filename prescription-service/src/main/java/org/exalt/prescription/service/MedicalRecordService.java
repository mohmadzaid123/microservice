package org.exalt.prescription.service;

import lombok.RequiredArgsConstructor;
import org.exalt.prescription.document.MedicalRecord;
import org.exalt.prescription.dto.MedicalRecordDTO;
import org.exalt.prescription.repository.MedicalRecordRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final ModelMapper modelMapper;

    public MedicalRecordDTO add(MedicalRecordDTO dto) {
        MedicalRecord r = modelMapper.map(dto, MedicalRecord.class);
        r.setId(null);
        if (r.getRecordDate() == null) {
            r.setRecordDate(LocalDate.now());
        }
        return modelMapper.map(medicalRecordRepository.save(r), MedicalRecordDTO.class);
    }

    public List<MedicalRecordDTO> getByPatient(Long patientId) {
        return medicalRecordRepository.findByPatientId(patientId).stream()
                .map(r -> modelMapper.map(r, MedicalRecordDTO.class))
                .toList();
    }

    public List<MedicalRecordDTO> getByPatientAndRange(Long patientId, LocalDate start, LocalDate end) {
        return medicalRecordRepository.findByPatientIdAndRecordDateBetween(patientId, start, end).stream()
                .map(r -> modelMapper.map(r, MedicalRecordDTO.class))
                .toList();
    }

    public List<MedicalRecordDTO> getByPatientAndType(Long patientId, String type) {
        return medicalRecordRepository.findByPatientIdAndRecordType(patientId, type).stream()
                .map(r -> modelMapper.map(r, MedicalRecordDTO.class))
                .toList();
    }
}
