package org.exalt.patient.service;

import lombok.RequiredArgsConstructor;
import org.exalt.patient.dto.PatientDTO;
import org.exalt.patient.entity.Patient;
import org.exalt.patient.exception.PatientNotFoundException;
import org.exalt.patient.repository.PatientRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PatientService {

    private final PatientRepository patientRepository;
    private final ModelMapper modelMapper;

    public List<PatientDTO> getAll() {
        return patientRepository.findAll().stream()
                .map(p -> modelMapper.map(p, PatientDTO.class))
                .toList();
    }

    public PatientDTO getById(Long id) {
        Patient patient = patientRepository.findById(id)
                .orElseThrow(() -> new PatientNotFoundException("Patient not found with id: " + id));
        return modelMapper.map(patient, PatientDTO.class);
    }

    public PatientDTO create(PatientDTO dto) {
        Patient patient = modelMapper.map(dto, Patient.class);
        patient.setId(null);
        return modelMapper.map(patientRepository.save(patient), PatientDTO.class);
    }

    public PatientDTO update(Long id, PatientDTO dto) {
        Patient existing = patientRepository.findById(id)
                .orElseThrow(() -> new PatientNotFoundException("Patient not found with id: " + id));
        existing.setFirstName(dto.getFirstName());
        existing.setLastName(dto.getLastName());
        existing.setEmail(dto.getEmail());
        existing.setPhone(dto.getPhone());
        existing.setDateOfBirth(dto.getDateOfBirth());
        existing.setBloodGroup(dto.getBloodGroup());
        return modelMapper.map(patientRepository.save(existing), PatientDTO.class);
    }

    public void delete(Long id) {
        if (!patientRepository.existsById(id)) {
            throw new PatientNotFoundException("Patient not found with id: " + id);
        }
        patientRepository.deleteById(id);
    }
}
