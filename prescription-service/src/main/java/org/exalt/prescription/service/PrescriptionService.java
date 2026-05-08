package org.exalt.prescription.service;

import lombok.RequiredArgsConstructor;
import org.exalt.prescription.document.Prescription;
import org.exalt.prescription.dto.PrescriptionDTO;
import org.exalt.prescription.exception.PrescriptionNotFoundException;
import org.exalt.prescription.repository.PrescriptionRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final ModelMapper modelMapper;

    public PrescriptionDTO add(PrescriptionDTO dto) {
        Prescription p = modelMapper.map(dto, Prescription.class);
        p.setId(null);
        if (p.getIssuedDate() == null) {
            p.setIssuedDate(LocalDate.now());
        }
        return modelMapper.map(prescriptionRepository.save(p), PrescriptionDTO.class);
    }

    public PrescriptionDTO getById(String id) {
        Prescription p = prescriptionRepository.findById(id)
                .orElseThrow(() -> new PrescriptionNotFoundException("Prescription not found: " + id));
        return modelMapper.map(p, PrescriptionDTO.class);
    }

    public List<PrescriptionDTO> getByPatient(Long patientId) {
        return prescriptionRepository.findByPatientId(patientId).stream()
                .map(p -> modelMapper.map(p, PrescriptionDTO.class))
                .toList();
    }

    public List<PrescriptionDTO> getByPatientAndRange(Long patientId, LocalDate start, LocalDate end) {
        return prescriptionRepository.findByPatientIdAndIssuedDateBetween(patientId, start, end).stream()
                .map(p -> modelMapper.map(p, PrescriptionDTO.class))
                .toList();
    }
}
