package com.optimed.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.optimed.TestSecurityConfig;
import com.optimed.dto.ReviewRequest;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.Review;
import com.optimed.entity.User;
import com.optimed.exception.NotFoundException;
import com.optimed.service.ReviewService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Behaviour of the reviews endpoints. Role and CSRF rules are tested against the real security
 * setup in {@link com.optimed.security.SecurityRulesTest}.
 */
@WebMvcTest(ReviewController.class)
@Import(TestSecurityConfig.class)
class ReviewControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private ReviewService reviewService;

  private UUID doctorId;
  private Review review;

  @BeforeEach
  void setUp() {
    doctorId = UUID.randomUUID();
    User doctorUser = User.builder().username("drsmith").password("$2a$10$hash").build();
    User patientUser = User.builder().username("alice").password("$2a$10$hash").build();

    review =
        Review.builder()
            .id(UUID.randomUUID())
            .doctor(
                DoctorProfile.builder().id(doctorId).fullName("Dr. Smith").user(doctorUser).build())
            .patient(
                PatientProfile.builder()
                    .id(UUID.randomUUID())
                    .fullName("Alice")
                    .user(patientUser)
                    .build())
            .rating(5)
            .comment("Excellent service.")
            .build();
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_savesItForTheLoggedInPatient() throws Exception {
    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("doctorId", doctorId.toString())
                .param("rating", "5")
                .param("comment", "Excellent doctor!"))
        .andExpect(status().isOk())
        .andExpect(content().string("Review submitted successfully!"));

    ArgumentCaptor<ReviewRequest> request = ArgumentCaptor.forClass(ReviewRequest.class);
    verify(reviewService).leaveReview(request.capture(), eq("alice"));
    assertThat(request.getValue().getDoctorId()).isEqualTo(doctorId);
    assertThat(request.getValue().getRating()).isEqualTo(5);
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_ignoresAPatientIdSentInTheForm() throws Exception {
    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("doctorId", doctorId.toString())
                .param("patientId", UUID.randomUUID().toString()) // someone else
                .param("rating", "1"))
        .andExpect(status().isOk());

    verify(reviewService).leaveReview(any(), eq("alice"));
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_rejectsRatingAboveFive() throws Exception {
    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("doctorId", doctorId.toString())
                .param("rating", "6"))
        .andExpect(status().isBadRequest());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_rejectsRatingBelowOne() throws Exception {
    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("doctorId", doctorId.toString())
                .param("rating", "0"))
        .andExpect(status().isBadRequest());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_rejectsMissingDoctor() throws Exception {
    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("rating", "4"))
        .andExpect(status().isBadRequest());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_rejectsCommentLongerThan1000Characters() throws Exception {
    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("doctorId", doctorId.toString())
                .param("rating", "4")
                .param("comment", "a".repeat(1001)))
        .andExpect(status().isBadRequest());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void leaveReview_returns404ForUnknownDoctor() throws Exception {
    doThrow(new NotFoundException("Doctor not found"))
        .when(reviewService)
        .leaveReview(any(), eq("alice"));

    mockMvc
        .perform(
            post("/reviews")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("doctorId", doctorId.toString())
                .param("rating", "4"))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void getDoctorReviews_returnsPublicReviewDataOnly() throws Exception {
    when(reviewService.getDoctorReviews(doctorId)).thenReturn(List.of(review));

    mockMvc
        .perform(get("/reviews/{doctorId}", doctorId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.size()").value(1))
        .andExpect(jsonPath("$[0].rating").value(5))
        .andExpect(jsonPath("$[0].comment").value("Excellent service."))
        .andExpect(jsonPath("$[0].patientName").value("Alice"))
        // No accounts, password hashes or back-references in the response
        .andExpect(jsonPath("$[0].patient").doesNotExist())
        .andExpect(jsonPath("$[0].doctor").doesNotExist())
        .andExpect(
            content()
                .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("$2a$"))));
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void getDoctorReviews_returnsEmptyListWhenDoctorHasNoReviews() throws Exception {
    when(reviewService.getDoctorReviews(doctorId)).thenReturn(List.of());

    mockMvc
        .perform(get("/reviews/{doctorId}", doctorId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.size()").value(0));
  }
}
