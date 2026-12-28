package com.optimed.service;

import com.optimed.exception.NotFoundException;
import com.optimed.dto.EditPatientRequest;
import com.optimed.entity.Appointment;
import com.optimed.entity.PatientProfile;
import com.optimed.repository.AppointmentRepository;
import com.optimed.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PatientService {
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;

    public long countPatients() {
        return patientRepository.count();
    }

    /** The patient profile of this user. Throws NotFoundException (404) if there is none. */
    public PatientProfile getByUsername(String username) {
        return patientRepository.findByUserUsername(username)
                .orElseThrow(() -> new NotFoundException("Patient not found"));
    }

    /** Throws NotFoundException (404) if there is no patient with this id. */
    public PatientProfile getPatientById(UUID id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Patient not found"));
    }

    public void updatePatientProfile(String username, EditPatientRequest request) {
        PatientProfile patient = getByUsername(username);

        patient.setFullName(request.getFullName());
        patient.setAddress(request.getAddress());
        patient.setPhoneNumber(request.getPhoneNumber());
        patient.setDateOfBirth(request.getDateOfBirth());
        patient.setMedicalHistory(request.getMedicalHistory());
        patient.setEmail(request.getEmail());

        if (request.getAvatarUrl() != null) {
            patient.setAvatarUrl(request.getAvatarUrl());
        }

        patientRepository.save(patient);
    }

    public List<PatientProfile> getRecentPatients(String doctorEmail) {
        return appointmentRepository.findTop5ByDoctorEmailOrderByAppointmentDateDesc(doctorEmail)
                .stream()
                .map(Appointment::getPatient)
                .distinct()
                .toList();
    }
}
