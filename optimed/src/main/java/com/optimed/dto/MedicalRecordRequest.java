package com.optimed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalRecordRequest {
    @NotNull(message = "Patient is required")
    private UUID patientId;

    @NotBlank
    @Size(min = 3, max = 50)
    private String diagnosis;

    @NotBlank(message = "Treatment plan is required")
    @Size(max = 240)
    private String treatmentPlan;

    @Size(max = 255, message = "Notes can be at most 255 characters")
    private String notes;
}
