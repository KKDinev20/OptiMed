package com.optimed.dto;

import com.optimed.entity.Prescription;

import java.time.LocalDate;
import java.util.UUID;

/**
 * What the prescriptions API returns. Keeps the entity (and its doctor/patient
 * relationships) out of the JSON.
 */
public record PrescriptionResponse(
        UUID id,
        String medicationDetails,
        String dosageInstructions,
        LocalDate dateIssued,
        String doctorName
) {
    public static PrescriptionResponse from(Prescription prescription) {
        return new PrescriptionResponse(
                prescription.getId(),
                prescription.getMedicationDetails(),
                prescription.getDosageInstructions(),
                prescription.getDateIssued(),
                prescription.getDoctor() != null ? prescription.getDoctor().getFullName() : null
        );
    }
}
