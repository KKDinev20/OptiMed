package com.optimed.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrescriptionRequest {

    @NotNull(message = "Patient is required")
    private UUID patientId;

    /** Set by the controller from the logged-in doctor, never taken from the form. */
    private UUID doctorId;

    @NotEmpty(message = "Details are required")
    @Size(max = 255)
    private String medicationDetails;

    @NotEmpty(message = "Instructions are required")
    @Size(max = 255)
    private String dosageInstructions;
}
