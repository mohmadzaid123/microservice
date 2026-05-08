package org.exalt.doctor.controller;

import lombok.RequiredArgsConstructor;
import org.exalt.doctor.dto.DoctorDTO;
import org.exalt.doctor.entity.Doctor;
import org.exalt.doctor.repository.DoctorRepository;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Phase 7.4: v1 and v2 live side by side.
 *
 *  GET /api/v1/doctors             -> List<DoctorDTO> (existing DoctorController)
 *  GET /api/v2/doctors             -> Page<DoctorDTO>, accepts page= size= sort=
 *  GET /api/v2/doctors?specialty=cardiology,oncology  -> filter by multi-specialty
 *
 * Same backend, two HTTP contracts. Old clients keep working; new clients
 * get pagination without forcing a flag-day migration.
 */
@RestController
@RequestMapping("/api/v2/doctors")
@RequiredArgsConstructor
public class DoctorControllerV2 {

    private final DoctorRepository doctorRepository;
    private final ModelMapper modelMapper;

    @GetMapping
    public ResponseEntity<Page<DoctorDTO>> list(
            @RequestParam(required = false) List<String> specialty,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<Doctor> page = (specialty == null || specialty.isEmpty())
                ? doctorRepository.findAll(pageable)
                : doctorRepository.findBySpecialtyIn(specialty, pageable);

        return ResponseEntity.ok(page.map(d -> modelMapper.map(d, DoctorDTO.class)));
    }
}
