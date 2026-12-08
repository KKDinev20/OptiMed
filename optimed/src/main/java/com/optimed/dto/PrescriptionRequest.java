package com.optimed.dto;

import jakarta.validation.constraints.NotEmpty;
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

    @NotNull
    private UUID patientId;

    @NotNull
    private UUID doctorId;

    @NotEmpty(message = "Details are required")
    private String medicationDetails;

    @NotEmpty(message = "Instructions are required")
    private String dosageInstructions;
}
