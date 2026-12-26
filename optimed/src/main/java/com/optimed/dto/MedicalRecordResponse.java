package com.optimed.dto;

import com.optimed.entity.MedicalRecord;

import java.time.LocalDate;
import java.util.UUID;

/**
 * What the medical records API returns. Keeps the entity (and its patient
 * relationship) out of the JSON.
 */
public record MedicalRecordResponse(
        UUID id,
        String diagnosis,
        String treatmentPlan,
        String notes,
        LocalDate recordDate
) {
    public static MedicalRecordResponse from(MedicalRecord record) {
        return new MedicalRecordResponse(
                record.getId(),
                record.getDiagnosis(),
                record.getTreatmentPlan(),
                record.getNotes(),
                record.getRecordDate()
        );
    }
}
