package com.optimed.web;

import com.optimed.dto.MedicalRecordRequest;
import com.optimed.dto.MedicalRecordResponse;
import com.optimed.service.AccessGuard;
import com.optimed.service.MedicalRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/doctor")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DOCTOR')")
public class MedicalRecordController {
    private final MedicalRecordService medicalRecordService;
    private final AccessGuard accessGuard;

    @PostMapping("/medical-record")
    public ResponseEntity<String> createMedicalRecord(@Valid @ModelAttribute MedicalRecordRequest request,
                                                      Principal principal) {
        accessGuard.requireDoctorTreatsPatient(request.getPatientId(), principal.getName());
        medicalRecordService.createMedicalRecord(request);
        return ResponseEntity.ok("Medical record saved successfully!");
    }

    @GetMapping("/medical-records/{patientId}")
    public List<MedicalRecordResponse> getMedicalRecords(@PathVariable UUID patientId, Principal principal) {
        accessGuard.requireDoctorTreatsPatient(patientId, principal.getName());
        return medicalRecordService.getRecordsForPatient(patientId).stream()
                .map(MedicalRecordResponse::from)
                .toList();
    }
}
