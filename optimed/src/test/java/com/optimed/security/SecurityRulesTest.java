package com.optimed.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.optimed.client.NotificationClient;
import com.optimed.service.AccessGuard;
import com.optimed.service.AppointmentService;
import com.optimed.service.DoctorService;
import com.optimed.service.MedicalRecordService;
import com.optimed.service.PatientService;
import com.optimed.service.PrescriptionService;
import com.optimed.service.ReviewService;
import com.optimed.service.UserService;
import com.optimed.web.DoctorController;
import com.optimed.web.ReviewController;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Role and CSRF rules, tested against the real {@link SecurityConfig}.
 *
 * <p>The other controller tests use TestSecurityConfig, which turns CSRF off and doesn't enable
 * method security, so they can't catch a wrong role name in @PreAuthorize or a form posted without
 * a CSRF token. These tests can.
 */
@WebMvcTest(controllers = {ReviewController.class, DoctorController.class})
@Import(SecurityConfig.class)
class SecurityRulesTest {

  @Autowired private MockMvc mockMvc;

  // Needed by SecurityConfig and the two controllers
  @MockitoBean private UserService userService;
  @MockitoBean private ReviewService reviewService;
  @MockitoBean private AppointmentService appointmentService;
  @MockitoBean private DoctorService doctorService;
  @MockitoBean private MedicalRecordService medicalRecordService;
  @MockitoBean private PrescriptionService prescriptionService;
  @MockitoBean private PatientService patientService;
  @MockitoBean private NotificationClient notificationClient;
  @MockitoBean private AccessGuard accessGuard;

  private final UUID doctorId = UUID.randomUUID();
  private final UUID reviewId = UUID.randomUUID();

  private MockHttpServletRequestBuilder postReview() {
    return post("/reviews")
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .param("doctorId", doctorId.toString())
        .param("rating", "5");
  }

  // ---- Posting a review: patients only, CSRF token required ------------------

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void patient_canPostReview_withCsrfToken() throws Exception {
    mockMvc.perform(postReview().with(csrf())).andExpect(status().isOk());

    verify(reviewService).leaveReview(any(), eq("alice"));
  }

  @Test
  @WithMockUser(username = "drsmith", roles = "DOCTOR")
  void doctor_cannotPostReview() throws Exception {
    mockMvc.perform(postReview().with(csrf())).andExpect(status().isForbidden());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  @WithMockUser(username = "admin", roles = "ADMIN")
  void admin_cannotPostReview() throws Exception {
    mockMvc.perform(postReview().with(csrf())).andExpect(status().isForbidden());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void postingReview_withoutCsrfToken_isRejected() throws Exception {
    mockMvc.perform(postReview()).andExpect(status().isForbidden());

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  @Test
  void anonymousUser_isSentToLogin_insteadOfPostingReview() throws Exception {
    mockMvc
        .perform(postReview().with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrlPattern("**/auth/login"));

    verify(reviewService, never()).leaveReview(any(), anyString());
  }

  // ---- Deleting a review: doctors only, CSRF token required ------------------

  @Test
  @WithMockUser(username = "drsmith", roles = "DOCTOR")
  void doctor_canDeleteReview_withCsrfToken() throws Exception {
    mockMvc
        .perform(post("/doctor/reviews/delete/{reviewId}", reviewId).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/doctor/reviews"));

    verify(reviewService).deleteReview(reviewId);
  }

  @Test
  @WithMockUser(username = "drsmith", roles = "DOCTOR")
  void deletingReview_withoutCsrfToken_isRejected() throws Exception {
    mockMvc
        .perform(post("/doctor/reviews/delete/{reviewId}", reviewId))
        .andExpect(status().isForbidden());

    verify(reviewService, never()).deleteReview(any());
  }

  @Test
  @WithMockUser(username = "alice", roles = "PATIENT")
  void patient_cannotDeleteReviews() throws Exception {
    mockMvc
        .perform(post("/doctor/reviews/delete/{reviewId}", reviewId).with(csrf()))
        .andExpect(status().isForbidden());

    verify(reviewService, never()).deleteReview(any());
  }

  // ---- Each role stays in its own area --------------------------------------

  @Test
  @WithMockUser(roles = "PATIENT")
  void patient_cannotOpenDoctorPages() throws Exception {
    mockMvc.perform(get("/doctor/dashboard")).andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(roles = "DOCTOR")
  void doctor_cannotOpenPatientPages() throws Exception {
    mockMvc.perform(get("/patient/dashboard")).andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(roles = "DOCTOR")
  void doctor_cannotOpenAdminPages() throws Exception {
    mockMvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
  }

  @Test
  void anonymousUser_isSentToLogin_fromDoctorPages() throws Exception {
    mockMvc
        .perform(get("/doctor/dashboard"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrlPattern("**/auth/login"));
  }
}
