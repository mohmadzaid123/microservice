package org.exalt.appointment.client;

import org.exalt.appointment.client.dto.DoctorResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "doctor-service")
public interface DoctorClient {

    @GetMapping("/api/doctors/{id}")
    DoctorResponseDto getDoctorById(@PathVariable Long id);

    @GetMapping("/api/doctors/{id}/availability")
    boolean isDoctorAvailable(@PathVariable Long id, @RequestParam String dateTime);
}
