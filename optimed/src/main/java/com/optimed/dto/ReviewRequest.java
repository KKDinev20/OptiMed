package com.optimed.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A review a patient submits. The patient is always the logged-in user, never a form field. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReviewRequest {
  @NotNull(message = "Doctor is required")
  private UUID doctorId;

  @Min(value = 1, message = "Rating must be between 1 and 5")
  @Max(value = 5, message = "Rating must be between 1 and 5")
  private int rating;

  @Size(max = 1000, message = "Comment can be at most 1000 characters")
  private String comment;
}
