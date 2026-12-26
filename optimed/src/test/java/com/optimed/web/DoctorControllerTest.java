package com.optimed.web;

import com.optimed.TestSecurityConfig;
import com.optimed.client.NotificationClient;
import com.optimed.dto.EditDoctorRequest;
import com.optimed.entity.*;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.entity.enums.Specialization;
import com.optimed.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.hateoas.CollectionModel;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DoctorController.class)
@ExtendWith(SpringExtension.class)
@Import(TestSecurityConfig.class)
class DoctorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppointmentService appointmentService;
    @MockitoBean
    private DoctorService doctorService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private MedicalRecordService medicalRecordService;
    @MockitoBean
    private PrescriptionService prescriptionService;
    @MockitoBean
    private PatientService patientService;
    @MockitoBean
    private ReviewService reviewService;
    @MockitoBean
    private NotificationClient notificationClient;
    @MockitoBean
    private AccessGuard accessGuard;

    private DoctorProfile doctorProfile;
    private PatientProfile patientProfile;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        doctorProfile = DoctorProfile.builder()
                .id(UUID.randomUUID())
                .fullName("doctor1")
                .user(User.builder().email("doctor1@example.com").build())
                .fullName("Dr. Test")
                .specialization(Specialization.CARDIOLOGY)
                .build();

        patientProfile = PatientProfile.builder()
                .id(UUID.randomUUID())
                .fullName("Test Patient")
                .build();

        appointment = Appointment.builder()
                .id(UUID.randomUUID())
                .status(AppointmentStatus.BOOKED)
                .patient(patientProfile)
                .doctor(doctorProfile)
                .appointmentDate(LocalDate.now().plusDays(2))
                .appointmentTime(LocalTime.of(10, 0))
                .build();
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldReturnDoctorDashboard() throws Exception {
        UUID doctorId = doctorProfile.getId();
        when(doctorService.findByUsername("doctor1")).thenReturn(Optional.of(doctorProfile));
        when(notificationClient.getNotificationsByEmail("doctor1@example.com")).thenReturn(CollectionModel.empty());
        when(appointmentService.countForDoctor(doctorId, AppointmentStatus.CANCELED)).thenReturn(1L);
        when(appointmentService.countForDoctor(doctorId, AppointmentStatus.BOOKED)).thenReturn(4L);
        when(appointmentService.countTodayForDoctor(doctorId)).thenReturn(2L);
        when(appointmentService.getUpcomingAppointmentsForDoctor(doctorId)).thenReturn(List.of(appointment));

        mockMvc.perform(get("/doctor/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/dashboard"))
                .andExpect(model().attribute("doctor", "Dr. Test"))
                .andExpect(model().attributeExists("recentPatients"))
                .andExpect(model().attributeExists("notifications"))
                .andExpect(model().attribute("cancelledAppointments", 1L))
                .andExpect(model().attribute("bookedAppointments", 4L))
                .andExpect(model().attribute("todaysAppointments", 2L))
                .andExpect(model().attribute("upcomingAppointments", List.of(appointment)));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldReturnDoctorAppointmentsPage() throws Exception {
        DoctorProfile doctorProfile = DoctorProfile.builder()
                .id(UUID.randomUUID())
                .fullName("Dr. Test")
                .specialization(Specialization.CARDIOLOGY)
                .build();

        when(doctorService.findByUsername("doctor1")).thenReturn(Optional.of(doctorProfile));

        Appointment appointment = Appointment.builder()
                .id(UUID.randomUUID())
                .doctor(doctorProfile)
                .status(AppointmentStatus.BOOKED)
                .patient(PatientProfile.builder().fullName("Test Patient").build())
                .appointmentDate(LocalDate.now().plusDays(2))
                .appointmentTime(LocalTime.of(10, 0))
                .build();

        List<Appointment> appointments = List.of(appointment);
        when(appointmentService.searchAppointments(eq(doctorProfile.getId()), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(appointments));

        mockMvc.perform(get("/doctor/appointments"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/appointments/list-appointments"))
                .andExpect(model().attributeExists("appointments"))
                .andExpect(model().attribute("appointments", appointments));
    }


    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldApproveAppointment() throws Exception {
        UUID appointmentId = appointment.getId();
        doNothing().when(appointmentService).approveAppointment(appointmentId);

        mockMvc.perform(post("/doctor/appointments/{appointmentId}/approve", appointmentId))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/appointments"))
                .andExpect(flash().attribute("success", "Appointment approved successfully."));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldRejectAppointment() throws Exception {
        UUID appointmentId = appointment.getId();

        mockMvc.perform(post("/doctor/appointments/{appointmentId}/reject", appointmentId))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/appointments"));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldCancelAppointment() throws Exception {
        UUID appointmentId = appointment.getId();

        mockMvc.perform(post("/doctor/appointments/{appointmentId}/cancel", appointmentId))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/appointments"));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldReturnAppointmentDetailsPage() throws Exception {
        when(accessGuard.appointmentForDoctor(appointment.getId(), "doctor1")).thenReturn(appointment);

        mockMvc.perform(get("/doctor/appointments/{appointmentId}", appointment.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/appointments/appointment-details"))
                .andExpect(model().attribute("appointment", appointment))
                .andExpect(model().attribute("appointment", hasProperty("patient", notNullValue())));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldReturnErrorWhenAppointmentNotFound() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        when(accessGuard.appointmentForDoctor(appointmentId, "doctor1"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found."));

        mockMvc.perform(get("/doctor/appointments/{appointmentId}", appointmentId))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/error"))
                .andExpect(model().attribute("error", "Appointment not found."));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldReturnDoctorSettingsPage() throws Exception {
        // What DoctorMapper builds from doctorProfile: email comes from the user, no avatar set.
        EditDoctorRequest editDoctorRequest = EditDoctorRequest.builder()
                .fullName("Dr. Test")
                .specialization(Specialization.CARDIOLOGY)
                .email("doctor1@example.com")
                .build();

        when(doctorService.findByUsername("doctor1")).thenReturn(Optional.of(doctorProfile));

        mockMvc.perform(get("/doctor/settings"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/settings"))
                .andExpect(model().attribute("doctor", editDoctorRequest))
                .andExpect(model().attributeExists("specializations"));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldUpdateDoctorProfile() throws Exception {
        EditDoctorRequest editDoctorRequest = EditDoctorRequest.builder()
                .fullName("Dr. Updated")
                .specialization(Specialization.CARDIOLOGY)
                .avatarUrl("/dashboard/img/default.png")
                .build();

        mockMvc.perform(post("/doctor/settings")
                        .flashAttr("editDoctorRequest", editDoctorRequest))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/dashboard"));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldViewPatientDetails() throws Exception {
        UUID patientId = patientProfile.getId();
        when(patientService.getPatientById(patientId)).thenReturn(patientProfile);
        when(doctorService.findByUsername("doctor1")).thenReturn(Optional.of(doctorProfile));

        mockMvc.perform(get("/doctor/patient/{id}", patientId))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/patients/patient-details"))
                .andExpect(model().attribute("patient", patientProfile));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldViewDoctorReviews() throws Exception {
        Review review = Review.builder()
                .id(UUID.randomUUID())
                .doctor(doctorProfile)
                .patient(patientProfile)
                .rating(5)
                .comment("Very helpful.")
                .build();
        List<Review> reviews = List.of(review);
        when(doctorService.findByUsername("doctor1")).thenReturn(Optional.of(doctorProfile));
        when(reviewService.getDoctorReviews(doctorProfile.getId())).thenReturn(reviews);

        mockMvc.perform(get("/doctor/reviews"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/reviews"))
                .andExpect(model().attribute("reviews", reviews));
    }

    @Test
    @WithMockUser(username = "doctor1", roles = {"DOCTOR"})
    void shouldDeleteReview() throws Exception {
        UUID reviewId = UUID.randomUUID();
        doNothing().when(reviewService).deleteReview(reviewId);

        mockMvc.perform(post("/doctor/reviews/delete/{reviewId}", reviewId))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/reviews"))
                .andExpect(flash().attribute("success", "Review deleted successfully."));
    }

    @Test
    @WithMockUser(username = "doctorB", roles = {"DOCTOR"})
    void approvingAnotherDoctorsAppointment_returns403() throws Exception {
        UUID appointmentId = appointment.getId();
        when(accessGuard.appointmentForDoctor(appointmentId, "doctorB"))
                .thenThrow(new AccessDeniedException("Access denied"));

        mockMvc.perform(post("/doctor/appointments/{appointmentId}/approve", appointmentId))
                .andExpect(status().isForbidden());

        verify(appointmentService, never()).approveAppointment(any());
    }

    @Test
    @WithMockUser(username = "doctorB", roles = {"DOCTOR"})
    void viewingPatientDoctorDoesNotTreat_returns403() throws Exception {
        UUID patientId = patientProfile.getId();
        doThrow(new AccessDeniedException("Not your patient"))
                .when(accessGuard).requireDoctorTreatsPatient(patientId, "doctorB");

        mockMvc.perform(get("/doctor/patient/{id}", patientId))
                .andExpect(status().isForbidden());

        verify(medicalRecordService, never()).getRecordsForPatient(any());
    }

    @Test
    @WithMockUser(username = "doctorB", roles = {"DOCTOR"})
    void deletingAnotherDoctorsReview_returns403() throws Exception {
        UUID reviewId = UUID.randomUUID();
        when(accessGuard.reviewForDoctor(reviewId, "doctorB"))
                .thenThrow(new AccessDeniedException("Access denied"));

        mockMvc.perform(post("/doctor/reviews/delete/{reviewId}", reviewId))
                .andExpect(status().isForbidden());

        verify(reviewService, never()).deleteReview(any());
    }
}
