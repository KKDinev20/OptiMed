package com.optimed.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RescheduleRequest {

  @NotNull(message = "Choose a new date")
  @FutureOrPresent(message = "The new date can't be in the past")
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate newDate;

  @NotNull(message = "Choose a new time")
  @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
  private LocalTime newTime;
}
