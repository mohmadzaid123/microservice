package org.exalt.appointment.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DoctorResponseDto {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String licenseNumber;
    private String specialty;
    private String phone;

    public static DoctorResponseDto unavailable(Long id) {
        DoctorResponseDto dto = new DoctorResponseDto();
        dto.setId(id);
        dto.setFirstName("UNAVAILABLE");
        return dto;
    }
}
