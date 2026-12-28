package com.optimed.mapper;

import com.optimed.dto.DoctorRequest;
import com.optimed.dto.EditDoctorRequest;
import com.optimed.entity.DoctorProfile;
import lombok.experimental.UtilityClass;

@UtilityClass
public class DoctorMapper {

    public EditDoctorRequest mapToEditDoctorRequest(DoctorProfile doctorProfile) {
        return EditDoctorRequest.builder()
                .fullName(doctorProfile.getFullName())
                .specialization(doctorProfile.getSpecialization())
                .experienceYears(doctorProfile.getExperienceYears())
                .email(doctorProfile.getUser().getEmail())
                .bio(doctorProfile.getBio())
                .availableDays(doctorProfile.getAvailableDays())
                .availableTimeSlots(doctorProfile.getAvailableTimeSlots())
                .contactInfo(doctorProfile.getContactInfo())
                .avatarUrl(doctorProfile.getAvatarUrl())
                .build();
    }

    public DoctorRequest mapToDoctorRequest(DoctorProfile doctor) {
        DoctorRequest dto = new DoctorRequest();
        dto.setId(doctor.getId());
        dto.setFullName(doctor.getFullName());
        dto.setSpecialization(doctor.getSpecialization());
        dto.setExperienceYears(doctor.getExperienceYears());
        dto.setEmail(doctor.getEmail());
        dto.setGender(doctor.getGender());
        dto.setBio(doctor.getBio());
        dto.setAvailableDays(doctor.getAvailableDays());
        dto.setAvailableTimeSlots(doctor.getAvailableTimeSlots());
        dto.setContactInfo(doctor.getContactInfo());
        dto.setAvatarUrl(doctor.getAvatarUrl());
        return dto;
    }
}
