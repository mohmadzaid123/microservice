package org.exalt.appointment.client;

import feign.Response;
import feign.codec.ErrorDecoder;
import org.exalt.appointment.exception.DoctorNotFoundException;
import org.exalt.appointment.exception.PatientNotFoundException;
import org.exalt.appointment.exception.RemoteServiceException;

/**
 * Translates HTTP errors from downstream services into domain exceptions
 * so the appointment-service can react without inspecting raw FeignException.
 *
 * Phase 1 contract:
 *   doctor-service  404  ->  DoctorNotFoundException
 *   patient-service 404  ->  PatientNotFoundException
 *   anything else        ->  RemoteServiceException (caller decides)
 */
public class CustomFeignErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultDecoder = new Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        if (response.status() == 404) {
            if (methodKey.startsWith("DoctorClient#")) {
                return new DoctorNotFoundException(
                        "Doctor not found (remote 404 from doctor-service): " + methodKey);
            }
            if (methodKey.startsWith("PatientClient#")) {
                return new PatientNotFoundException(
                        "Patient not found (remote 404 from patient-service): " + methodKey);
            }
        }
        if (response.status() >= 500) {
            return new RemoteServiceException(
                    "Downstream service error " + response.status() + " on " + methodKey);
        }
        return defaultDecoder.decode(methodKey, response);
    }
}
