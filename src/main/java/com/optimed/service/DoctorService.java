package com.optimed.service;

import com.optimed.exception.NotFoundException;
import com.optimed.dto.EditDoctorRequest;
import com.optimed.entity.DoctorProfile;
import com.optimed.repository.DoctorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DoctorService {
    private final DoctorRepository doctorRepository;

    public long countDoctors() {
        return doctorRepository.count();
    }

    public Optional<DoctorProfile> findByUsername(String username) {
        return doctorRepository.findByUserUsername(username);
    }

    /** The doctor profile of this user. Throws NotFoundException (404) if there is none. */
    public DoctorProfile getByUsername(String username) {
        return findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Doctor not found"));
    }

    public String getDoctorFullName(String username) {
        return findByUsername(username)
                .map(DoctorProfile::getFullName)
                .orElseThrow(() -> new NotFoundException("Doctor not found for username: " + username));
    }

    public void updateDoctorProfile(String username, EditDoctorRequest request) {
        DoctorProfile doctor = getByUsername(username);

        doctor.setFullName(request.getFullName());
        doctor.setSpecialization(request.getSpecialization());
        doctor.setExperienceYears(request.getExperienceYears());
        doctor.setBio(request.getBio());
        doctor.setAvailableDays(request.getAvailableDays() != null ? new HashSet<>(request.getAvailableDays()) : new HashSet<>());
        doctor.setContactInfo(request.getContactInfo());
        doctor.setAvailableTimeSlots(request.getAvailableTimeSlots());


        if (request.getAvatarUrl() != null) {
            doctor.setAvatarUrl(request.getAvatarUrl());
        }

        doctorRepository.save(doctor);
    }

    /** Throws NotFoundException (404) if there is no doctor with this id. */
    public DoctorProfile getById(UUID doctorId) {
        return doctorRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("Doctor not found"));
    }
}
