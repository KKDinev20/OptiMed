package com.optimed.dto;

import com.optimed.entity.TimeSlot;
import com.optimed.entity.enums.Gender;
import com.optimed.entity.enums.Specialization;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DoctorRequest {

    private UUID id;

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 50, message = "Full name must be between 2 and 50 characters")
    private String fullName;

    @NotNull(message = "Specialization is required")
    private Specialization specialization;

    @Min(value = 0, message = "Experience years cannot be negative")
    @Max(value = 50, message = "Experience cannot exceed 50 years")
    private int experienceYears;

    @Email(message = "Invalid email format")
    @NotBlank(message = "Email is required")
    private String email;

    private MultipartFile avatarFile;

    @NotNull(message = "Gender is required")
    private Gender gender;

    @NotBlank(message = "Bio is required")
    @Size(max = 500, message = "Bio cannot exceed 500 characters")
    private String bio;

    @NotEmpty(message = "Available days cannot be empty")
    private Set<DayOfWeek> availableDays;

    @NotEmpty(message = "Available time slots cannot be empty")
    private List<TimeSlot> availableTimeSlots = new ArrayList<>();

    @Size(max = 255, message = "Contact info cannot exceed 255 characters")
    private String contactInfo;

    private String avatarUrl;

}
