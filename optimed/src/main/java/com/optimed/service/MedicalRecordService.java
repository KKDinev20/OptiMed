package com.optimed.service;

import com.optimed.dto.MedicalRecordRequest;
import com.optimed.entity.MedicalRecord;
import com.optimed.entity.PatientProfile;
import com.optimed.repository.MedicalRecordRepository;
import com.optimed.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class MedicalRecordService {
    private final MedicalRecordRepository medicalRecordRepository;
    private final PatientRepository patientProfileRepository;

    public List<MedicalRecord> getRecordsForPatient(UUID patientId) {
        return medicalRecordRepository.findByPatientId(patientId);
    }


    public void createMedicalRecord(MedicalRecordRequest request) {
        PatientProfile patient = patientProfileRepository.findById(request.getPatientId())
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));

        MedicalRecord record = MedicalRecord.builder()
                .patient(patient)
                .diagnosis(request.getDiagnosis())
                .treatmentPlan(request.getTreatmentPlan())
                .recordDate(LocalDate.now())
                .notes(request.getNotes())
                .build();

        medicalRecordRepository.save(record);
    }
}