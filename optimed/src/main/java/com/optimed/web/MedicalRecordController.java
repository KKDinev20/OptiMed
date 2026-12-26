package com.optimed.web;

import com.optimed.dto.MedicalRecordRequest;
import com.optimed.entity.MedicalRecord;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.User;
import com.optimed.service.AccessGuard;
import com.optimed.service.MedicalRecordService;
import com.optimed.service.PatientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/doctor")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DOCTOR')")
public class MedicalRecordController {
    private final MedicalRecordService medicalRecordService;
    private final PatientService patientService;
    private final AccessGuard accessGuard;

    @PostMapping("/medical-record")
    public ResponseEntity<String> createMedicalRecord(@ModelAttribute MedicalRecordRequest request) {
        medicalRecordService.createMedicalRecord(request);
        return ResponseEntity.ok("Medical record saved successfully!");
    }

    @GetMapping("/medical-records/{patientId}")
    public List<MedicalRecord> getMedicalRecords(@PathVariable UUID patientId) {
        PatientProfile patient = patientService.getPatientById(patientId);
        accessGuard.requireDoctorTreatsPatient(patientId, patient.getUser().getUsername());
        return medicalRecordService.getRecordsForPatient(patientId);
    }
}
