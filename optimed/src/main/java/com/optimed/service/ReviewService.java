package com.optimed.service;

import com.optimed.dto.ReviewRequest;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.Review;
import com.optimed.exception.NotFoundException;
import com.optimed.repository.DoctorRepository;
import com.optimed.repository.PatientRepository;
import com.optimed.repository.ReviewRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ReviewService {
  private final ReviewRepository reviewRepository;
  private final DoctorRepository doctorRepository;
  private final PatientRepository patientRepository;

  /** Saves a review by the patient with this username. */
  public void leaveReview(ReviewRequest request, String patientUsername) {
    DoctorProfile doctor =
        doctorRepository
            .findById(request.getDoctorId())
            .orElseThrow(() -> new NotFoundException("Doctor not found"));

    PatientProfile patient =
        patientRepository
            .findByUserUsername(patientUsername)
            .orElseThrow(() -> new NotFoundException("Patient not found"));

    Review review =
        Review.builder()
            .doctor(doctor)
            .patient(patient)
            .rating(request.getRating())
            .comment(request.getComment())
            .build();

    reviewRepository.save(review);
  }

  public List<Review> getDoctorReviews(UUID doctorId) {
    return reviewRepository.findByDoctorId(doctorId);
  }

  public void deleteReview(UUID reviewId) {
    reviewRepository.deleteById(reviewId);
  }
}
