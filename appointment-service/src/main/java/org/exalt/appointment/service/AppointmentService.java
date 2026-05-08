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
import org.exalt.appointment.event.AppointmentEventProducer;
import org.exalt.appointment.exception.AppointmentNotFoundException;
import org.exalt.appointment.repository.AppointmentRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorClient doctorClient;
    private final PatientClient patientClient;
    private final ModelMapper modelMapper;
    private final AppointmentEventProducer events;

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

    public AppointmentDTO book(AppointmentDTO dto) {
        // Phase 3: cross-service calls are now wrapped in resilience patterns.
        // - getDoctor:  CircuitBreaker + Bulkhead — if doctor-service is down or saturated,
        //               fall back to a degraded DoctorResponseDto rather than failing booking.
        // - getPatient: Retry — transient connection errors are retried up to 3x.
        getDoctor(dto.getDoctorId());
        getPatient(dto.getPatientId());

        Appointment a = modelMapper.map(dto, Appointment.class);
        a.setId(null);
        a.setStatus(AppointmentStatus.SCHEDULED);
        Appointment saved = appointmentRepository.save(a);
        events.publishBooked(saved);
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

    public AppointmentDTO cancel(Long id) {
        Appointment a = appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
        a.setStatus(AppointmentStatus.CANCELLED);
        Appointment saved = appointmentRepository.save(a);
        events.publishCancelled(saved);
        return modelMapper.map(saved, AppointmentDTO.class);
    }

    public AppointmentDTO complete(Long id) {
        Appointment a = appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
        a.setStatus(AppointmentStatus.COMPLETED);
        Appointment saved = appointmentRepository.save(a);
        events.publishCompleted(saved);
        return modelMapper.map(saved, AppointmentDTO.class);
    }
}
