package org.exalt.doctor.repository;

import org.exalt.doctor.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    boolean existsByEmail(String email);
    boolean existsByLicenseNumber(String licenseNumber);

    // Phase 7.4: v2 endpoint pagination + multi-specialty filter.
    Page<Doctor> findBySpecialtyIn(List<String> specialties, Pageable pageable);
}
