package com.optimed.web;

import com.optimed.dto.PrescriptionRequest;
import com.optimed.dto.PrescriptionResponse;
import com.optimed.entity.DoctorProfile;
import com.optimed.exception.NotFoundException;
import com.optimed.service.AccessGuard;
import com.optimed.service.DoctorService;
import com.optimed.service.PrescriptionService;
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
public class PrescriptionController {
    private final PrescriptionService prescriptionService;
    private final DoctorService doctorService;
    private final AccessGuard accessGuard;

    @PostMapping("/prescription")
    public ResponseEntity<String> createPrescription(@Valid @ModelAttribute PrescriptionRequest request,
                                                     Principal principal) {
        accessGuard.requireDoctorTreatsPatient(request.getPatientId(), principal.getName());

        // The prescribing doctor is always the logged-in doctor, whatever the form sent.
        DoctorProfile doctor = doctorService.findByUsername(principal.getName())
                .orElseThrow(() -> new NotFoundException("Doctor not found"));
        request.setDoctorId(doctor.getId());

        prescriptionService.createPrescription(request);
        return ResponseEntity.ok("Prescription saved successfully!");
    }

    @GetMapping("/prescriptions/{patientId}")
    public List<PrescriptionResponse> getPrescriptions(@PathVariable UUID patientId, Principal principal) {
        accessGuard.requireDoctorTreatsPatient(patientId, principal.getName());
        return prescriptionService.getPrescriptionsForPatient(patientId).stream()
                .map(PrescriptionResponse::from)
                .toList();
    }
}
