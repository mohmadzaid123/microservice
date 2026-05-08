package org.exalt.prescription.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.util.List;

@Document(collection = "prescriptions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Prescription {
    @Id
    private String id;

    private Long appointmentId;
    private Long patientId;
    private Long doctorId;

    private LocalDate issuedDate;
    private String diagnosis;
    private List<String> medications;
    private String notes;
}
