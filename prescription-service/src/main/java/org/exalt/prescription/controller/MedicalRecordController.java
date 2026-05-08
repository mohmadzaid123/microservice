package org.exalt.prescription.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.exalt.prescription.dto.MedicalRecordDTO;
import org.exalt.prescription.service.MedicalRecordService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/medical-records")
@RequiredArgsConstructor
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;

    @PostMapping
    public ResponseEntity<MedicalRecordDTO> add(@Valid @RequestBody MedicalRecordDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicalRecordService.add(dto));
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<List<MedicalRecordDTO>> getByPatient(@PathVariable Long patientId) {
        return ResponseEntity.ok(medicalRecordService.getByPatient(patientId));
    }

    @GetMapping("/patient/{patientId}/range")
    public ResponseEntity<List<MedicalRecordDTO>> getByPatientAndRange(
            @PathVariable Long patientId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return ResponseEntity.ok(medicalRecordService.getByPatientAndRange(patientId, start, end));
    }

    @GetMapping("/patient/{patientId}/type")
    public ResponseEntity<List<MedicalRecordDTO>> getByPatientAndType(
            @PathVariable Long patientId,
            @RequestParam String type) {
        return ResponseEntity.ok(medicalRecordService.getByPatientAndType(patientId, type));
    }
}
