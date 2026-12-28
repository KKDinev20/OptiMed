package com.optimed.dto;

import com.optimed.entity.Review;
import java.util.UUID;

/**
 * What the reviews API returns. Only public review data: no user accounts, emails or password
 * hashes, and no doctor/patient back-references that would loop in JSON.
 */
public record ReviewResponse(UUID id, int rating, String comment, String patientName) {

  public static ReviewResponse from(Review review) {
    return new ReviewResponse(
        review.getId(),
        review.getRating(),
        review.getComment(),
        review.getPatient() != null ? review.getPatient().getFullName() : null);
  }
}
