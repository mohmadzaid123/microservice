package org.exalt.appointment.service;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.appointment.client.DoctorClient;
import org.exalt.appointment.client.PatientClient;
import org.exalt.appointment.client.dto.DoctorResponseDto;
import org.exalt.appointment.client.dto.PatientResponseDto;
import org.exalt.appointment.dto.AppointmentDTO;
import org.exalt.appointment.entity.Appointment;
import org.exalt.appointment.enums.AppointmentStatus;
import org.exalt.appointment.event.AppointmentEvent;
import org.exalt.appointment.event.AppointmentTopics;
import org.exalt.appointment.event.OutboxEventWriter;
import org.exalt.appointment.exception.AppointmentNotFoundException;
import org.exalt.appointment.repository.AppointmentRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorClient doctorClient;
    private final PatientClient patientClient;
    private final ModelMapper modelMapper;
    private final OutboxEventWriter outbox;

    public List<AppointmentDTO> getAll() {
        return appointmentRepository.findAll().stream()
                .map(a -> modelMapper.map(a, AppointmentDTO.class))
                .toList();
    }

    public AppointmentDTO getById(Long id) {
        Appointment a = appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
        return modelMapper.map(a, AppointmentDTO.class);
    }

    @Transactional
    public AppointmentDTO book(AppointmentDTO dto) {
        // Cross-service validation, wrapped in resilience patterns.
        getDoctor(dto.getDoctorId());
        getPatient(dto.getPatientId());

        Appointment a = modelMapper.map(dto, Appointment.class);
        a.setId(null);
        a.setStatus(AppointmentStatus.SCHEDULED);
        Appointment saved = appointmentRepository.save(a);
        // Same transaction: write the outbox row. Either both commit or both
        // roll back. The scheduled publisher pushes to Kafka asynchronously.
        outbox.write(AppointmentTopics.BOOKED, "Appointment", saved.getId(),
                eventOf(saved, "BOOKED"));
        return modelMapper.map(saved, AppointmentDTO.class);
    }

    @Transactional
    public AppointmentDTO cancel(Long id) {
        Appointment a = appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
        a.setStatus(AppointmentStatus.CANCELLED);
        Appointment saved = appointmentRepository.save(a);
        outbox.write(AppointmentTopics.CANCELLED, "Appointment", saved.getId(),
                eventOf(saved, "CANCELLED"));
        return modelMapper.map(saved, AppointmentDTO.class);
    }

    @Transactional
    public AppointmentDTO complete(Long id) {
        Appointment a = appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
        a.setStatus(AppointmentStatus.COMPLETED);
        Appointment saved = appointmentRepository.save(a);
        outbox.write(AppointmentTopics.COMPLETED, "Appointment", saved.getId(),
                eventOf(saved, "COMPLETED"));
        return modelMapper.map(saved, AppointmentDTO.class);
    }

    @CircuitBreaker(name = "doctorServiceCB", fallbackMethod = "getDoctorFallback")
    @Bulkhead(name = "doctorServiceBulkhead")
    public DoctorResponseDto getDoctor(Long id) {
        return doctorClient.getDoctorById(id);
    }

    @SuppressWarnings("unused")
    private DoctorResponseDto getDoctorFallback(Long id, Throwable ex) {
        log.warn("doctor-service unavailable, fallback for id={} cause={}", id, ex.toString());
        return DoctorResponseDto.unavailable(id);
    }

    @Retry(name = "patientServiceRetry")
    public PatientResponseDto getPatient(Long id) {
        log.debug("calling patient-service for id={}", id);
        return patientClient.getPatientById(id);
    }

    private AppointmentEvent eventOf(Appointment a, String type) {
        return new AppointmentEvent(
                UUID.randomUUID().toString(),
                type,
                a.getId(),
                a.getDoctorId(),
                a.getPatientId(),
                a.getAppointmentDate(),
                a.getAppointmentTime(),
                Instant.now());
    }
}
