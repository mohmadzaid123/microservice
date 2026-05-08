package org.exalt.appointment.client;

import feign.Request;
import feign.RequestTemplate;
import feign.Response;
import org.exalt.appointment.exception.DoctorNotFoundException;
import org.exalt.appointment.exception.PatientNotFoundException;
import org.exalt.appointment.exception.RemoteServiceException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class CustomFeignErrorDecoderTest {

    private final CustomFeignErrorDecoder decoder = new CustomFeignErrorDecoder();

    @Test
    void doctorClient404_maps_to_DoctorNotFoundException() {
        Exception result = decoder.decode("DoctorClient#getDoctorById(Long)", response(404));
        assertThat(result).isInstanceOf(DoctorNotFoundException.class);
    }

    @Test
    void patientClient404_maps_to_PatientNotFoundException() {
        Exception result = decoder.decode("PatientClient#getPatientById(Long)", response(404));
        assertThat(result).isInstanceOf(PatientNotFoundException.class);
    }

    @Test
    void downstream5xx_maps_to_RemoteServiceException() {
        Exception result = decoder.decode("DoctorClient#getDoctorById(Long)", response(503));
        assertThat(result).isInstanceOf(RemoteServiceException.class);
    }

    @Test
    void unknown4xx_falls_through_to_default_decoder() {
        Exception result = decoder.decode("DoctorClient#getDoctorById(Long)", response(400));
        // Default decoder produces a FeignException, not one of our domain types.
        assertThat(result)
                .isNotInstanceOf(DoctorNotFoundException.class)
                .isNotInstanceOf(PatientNotFoundException.class)
                .isNotInstanceOf(RemoteServiceException.class);
    }

    private Response response(int status) {
        Request request = Request.create(
                Request.HttpMethod.GET,
                "http://localhost/whatever",
                Collections.emptyMap(),
                Request.Body.empty(),
                new RequestTemplate());
        return Response.builder()
                .request(request)
                .status(status)
                .reason("test")
                .headers(Collections.emptyMap())
                .body(new byte[0])
                .build();
    }

    @SuppressWarnings("unused")
    private static byte[] empty() {
        return "".getBytes(StandardCharsets.UTF_8);
    }
}
