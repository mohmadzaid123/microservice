package org.exalt.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Each route's CircuitBreaker filter forwards to one of these endpoints when
 * the downstream is open or timed out. Returning a degraded but useful body
 * (instead of a raw 500) lets clients render a cached / placeholder UI.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @GetMapping("/doctors")
    @PostMapping("/doctors")
    public ResponseEntity<Map<String, Object>> doctors() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "error", "DOCTOR_SERVICE_UNAVAILABLE",
                "message", "doctor-service is temporarily unavailable, please retry shortly",
                "fallback", true));
    }

    @GetMapping("/patients")
    @PostMapping("/patients")
    public ResponseEntity<Map<String, Object>> patients() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "error", "PATIENT_SERVICE_UNAVAILABLE",
                "message", "patient-service is temporarily unavailable, please retry shortly",
                "fallback", true));
    }

    @GetMapping("/appointments")
    @PostMapping("/appointments")
    public ResponseEntity<Map<String, Object>> appointments() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "error", "APPOINTMENT_SERVICE_UNAVAILABLE",
                "message", "appointment-service is temporarily unavailable, please retry shortly",
                "fallback", true));
    }
}
