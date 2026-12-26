package com.optimed.service;

import com.optimed.entity.Appointment;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.Review;
import com.optimed.entity.User;
import com.optimed.repository.AppointmentRepository;
import com.optimed.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class AccessGuardTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @InjectMocks
    private AccessGuard accessGuard;

    private UUID appointmentId;
    private UUID reviewId;
    private PatientProfile patientA;
    private DoctorProfile doctorA;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        appointmentId = UUID.randomUUID();
        reviewId = UUID.randomUUID();

        patientA = PatientProfile.builder()
                .id(UUID.randomUUID())
                .user(User.builder().id(UUID.randomUUID()).username("patientA").build())
                .fullName("Alice Patient")
                .build();

        doctorA = DoctorProfile.builder()
                .id(UUID.randomUUID())
                .user(User.builder().id(UUID.randomUUID()).username("doctorA").build())
                .fullName("Dr. Adams")
                .build();

        appointment = Appointment.builder()
                .id(appointmentId)
                .patient(patientA)
                .doctor(doctorA)
                .build();
    }

    @Nested
    class AppointmentForPatient {

        @Test
        void returnsAppointmentToItsPatient() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            Appointment result = accessGuard.appointmentForPatient(appointmentId, "patientA");

            assertThat(result).isSameAs(appointment);
        }

        @Test
        void deniesAnotherPatient() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForPatient(appointmentId, "patientB"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void deniesTheAppointmentsDoctorOnThePatientCheck() {
            // A doctor must not pass a patient check just because they're on the appointment.
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForPatient(appointmentId, "doctorA"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void deniesWhenAppointmentHasNoPatient() {
            appointment.setPatient(null);
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForPatient(appointmentId, "patientA"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void deniesWhenUsernameIsNull() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForPatient(appointmentId, null))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void returns404WhenAppointmentDoesNotExist() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> accessGuard.appointmentForPatient(appointmentId, "patientA"))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(HttpStatus.NOT_FOUND));
        }
    }

    @Nested
    class AppointmentForDoctor {

        @Test
        void returnsAppointmentToItsDoctor() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            Appointment result = accessGuard.appointmentForDoctor(appointmentId, "doctorA");

            assertThat(result).isSameAs(appointment);
        }

        @Test
        void deniesAnotherDoctor() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForDoctor(appointmentId, "doctorB"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void deniesThePatientOnTheDoctorCheck() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForDoctor(appointmentId, "patientA"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void deniesWhenAppointmentHasNoDoctor() {
            appointment.setDoctor(null);
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.of(appointment));

            assertThatThrownBy(() -> accessGuard.appointmentForDoctor(appointmentId, "doctorA"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void returns404WhenAppointmentDoesNotExist() {
            when(appointmentRepository.findById(appointmentId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> accessGuard.appointmentForDoctor(appointmentId, "doctorA"))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(HttpStatus.NOT_FOUND));
        }
    }

    @Nested
    class RequireDoctorTreatsPatient {

        @Test
        void allowsDoctorWithAnAppointmentWithThePatient() {
            when(appointmentRepository.existsByPatient_IdAndDoctor_User_Username(patientA.getId(), "doctorA"))
                    .thenReturn(true);

            assertThatCode(() -> accessGuard.requireDoctorTreatsPatient(patientA.getId(), "doctorA"))
                    .doesNotThrowAnyException();
        }

        @Test
        void deniesDoctorWithoutAnAppointmentWithThePatient() {
            when(appointmentRepository.existsByPatient_IdAndDoctor_User_Username(patientA.getId(), "doctorB"))
                    .thenReturn(false);

            assertThatThrownBy(() -> accessGuard.requireDoctorTreatsPatient(patientA.getId(), "doctorB"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage("Not your patient");
        }
    }

    @Nested
    class ReviewForDoctor {

        private Review review;

        @BeforeEach
        void setUpReview() {
            review = Review.builder()
                    .id(reviewId)
                    .doctor(doctorA)
                    .patient(patientA)
                    .rating(4)
                    .comment("Good visit.")
                    .build();
        }

        @Test
        void returnsReviewToTheReviewedDoctor() {
            when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));

            Review result = accessGuard.reviewForDoctor(reviewId, "doctorA");

            assertThat(result).isSameAs(review);
        }

        @Test
        void deniesAnotherDoctor() {
            when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));

            assertThatThrownBy(() -> accessGuard.reviewForDoctor(reviewId, "doctorB"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void deniesThePatientWhoWroteIt() {
            // Writing a review doesn't make you allowed to delete it through the doctor route.
            when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));

            assertThatThrownBy(() -> accessGuard.reviewForDoctor(reviewId, "patientA"))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        void returns404WhenReviewDoesNotExist() {
            when(reviewRepository.findById(reviewId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> accessGuard.reviewForDoctor(reviewId, "doctorA"))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(HttpStatus.NOT_FOUND));
        }
    }
}