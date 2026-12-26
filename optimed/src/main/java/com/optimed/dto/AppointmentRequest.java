package com.optimed.dto;

import com.optimed.entity.enums.Specialization;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AppointmentRequest {
    @NotNull(message = "Choose a doctor")
    private UUID doctorId;

    private UUID patientId;

    @NotNull(message = "Choose a date")
    @FutureOrPresent(message = "The appointment date can't be in the past")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate appointmentDate;

    @NotNull(message = "Choose a time")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime appointmentTime;

    private Specialization specialization;

    @Size(max = 500, message = "Reason can be at most 500 characters")
    private String reason;

}
