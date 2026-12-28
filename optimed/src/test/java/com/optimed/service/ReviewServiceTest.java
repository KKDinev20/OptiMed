package com.optimed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.optimed.dto.ReviewRequest;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.Review;
import com.optimed.exception.NotFoundException;
import com.optimed.repository.DoctorRepository;
import com.optimed.repository.PatientRepository;
import com.optimed.repository.ReviewRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

  @Mock private ReviewRepository reviewRepository;
  @Mock private DoctorRepository doctorRepository;
  @Mock private PatientRepository patientRepository;

  @InjectMocks private ReviewService reviewService;

  private UUID doctorId;
  private DoctorProfile doctor;
  private PatientProfile patient;
  private ReviewRequest reviewRequest;

  @BeforeEach
  void setUp() {
    doctorId = UUID.randomUUID();
    doctor = DoctorProfile.builder().id(doctorId).fullName("Dr. John Doe").build();
    patient = PatientProfile.builder().id(UUID.randomUUID()).fullName("John Smith").build();
    reviewRequest =
        ReviewRequest.builder().doctorId(doctorId).rating(5).comment("Excellent doctor!").build();
  }

  @Test
  void leaveReview_savesReviewByTheLoggedInPatient() {
    when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
    when(patientRepository.findByUserUsername("john")).thenReturn(Optional.of(patient));

    reviewService.leaveReview(reviewRequest, "john");

    ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
    verify(reviewRepository).save(saved.capture());
    assertThat(saved.getValue().getPatient()).isSameAs(patient);
    assertThat(saved.getValue().getDoctor()).isSameAs(doctor);
    assertThat(saved.getValue().getRating()).isEqualTo(5);
    assertThat(saved.getValue().getComment()).isEqualTo("Excellent doctor!");
  }

  @Test
  void leaveReview_throwsNotFoundForUnknownDoctor() {
    when(doctorRepository.findById(doctorId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> reviewService.leaveReview(reviewRequest, "john"))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Doctor not found");
    verify(reviewRepository, never()).save(any());
  }

  @Test
  void leaveReview_throwsNotFoundWhenUserHasNoPatientProfile() {
    when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
    when(patientRepository.findByUserUsername("doctorUser")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> reviewService.leaveReview(reviewRequest, "doctorUser"))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Patient not found");
    verify(reviewRepository, never()).save(any());
  }

  @Test
  void getDoctorReviews_returnsReviewsForThatDoctor() {
    Review review =
        Review.builder().doctor(doctor).patient(patient).rating(4).comment("Good").build();
    when(reviewRepository.findByDoctorId(doctorId)).thenReturn(List.of(review));

    assertThat(reviewService.getDoctorReviews(doctorId)).containsExactly(review);
  }

  @Test
  void deleteReview_deletesById() {
    UUID reviewId = UUID.randomUUID();

    reviewService.deleteReview(reviewId);

    verify(reviewRepository).deleteById(reviewId);
  }
}
