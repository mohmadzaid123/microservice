package org.exalt.doctor.service;

import lombok.RequiredArgsConstructor;
import org.exalt.doctor.dto.DoctorDTO;
import org.exalt.doctor.entity.Doctor;
import org.exalt.doctor.exception.DoctorNotFoundException;
import org.exalt.doctor.repository.DoctorRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final ModelMapper modelMapper;

    public List<DoctorDTO> getAll() {
        return doctorRepository.findAll().stream()
                .map(d -> modelMapper.map(d, DoctorDTO.class))
                .toList();
    }

    public DoctorDTO getById(Long id) {
        Doctor doctor = doctorRepository.findById(id)
                .orElseThrow(() -> new DoctorNotFoundException("Doctor not found with id: " + id));
        return modelMapper.map(doctor, DoctorDTO.class);
    }

    public DoctorDTO create(DoctorDTO dto) {
        Doctor doctor = modelMapper.map(dto, Doctor.class);
        doctor.setId(null);
        return modelMapper.map(doctorRepository.save(doctor), DoctorDTO.class);
    }

    public void delete(Long id) {
        if (!doctorRepository.existsById(id)) {
            throw new DoctorNotFoundException("Doctor not found with id: " + id);
        }
        doctorRepository.deleteById(id);
    }

    /**
     * Phase 1 stub. Real availability requires checking the appointment-service —
     * which would create a circular dependency, so the appointment-service is the
     * one that owns this check. For now, doctors are always available if they exist.
     */
    public boolean isAvailable(Long id, String dateTime) {
        return doctorRepository.existsById(id);
    }
}
