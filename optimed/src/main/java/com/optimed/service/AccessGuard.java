package com.optimed.service;

import com.optimed.entity.Appointment;
import com.optimed.entity.Review;
import com.optimed.entity.User;
import com.optimed.repository.AppointmentRepository;
import com.optimed.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Single place for ownership (IDOR) checks.
 *
 * Every method either returns the loaded entity or throws:
 *  - ResponseStatusException(404) if the entity does not exist
 *  - AccessDeniedException if it exists but does not belong to the caller.
 *    Spring Security's ExceptionTranslationFilter turns this into 403,
 *    exactly like a failed @PreAuthorize.
 *
 * Controllers pass the authenticated username (principal.getName()),
 * never an id taken from the request, as the identity to check against.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccessGuard {

    private final AppointmentRepository appointmentRepository;
    private final ReviewRepository reviewRepository;

    /** Appointment must belong to the logged-in patient. */
    public Appointment appointmentForPatient(UUID appointmentId, String username) {
        Appointment appointment = loadAppointment(appointmentId);
        User owner = appointment.getPatient() != null ? appointment.getPatient().getUser() : null;
        requireSameUser(owner, username);
        return appointment;
    }

    /** Appointment must be booked with the logged-in doctor. */
    public Appointment appointmentForDoctor(UUID appointmentId, String username) {
        Appointment appointment = loadAppointment(appointmentId);
        User owner = appointment.getDoctor() != null ? appointment.getDoctor().getUser() : null;
        requireSameUser(owner, username);
        return appointment;
    }

    /** Doctor may see a patient's profile, records and prescriptions only if they have an appointment with them. */
    public void requireDoctorTreatsPatient(UUID patientId, String username) {
        if (!appointmentRepository.existsByPatient_IdAndDoctor_User_Username(patientId, username)) {
            throw new AccessDeniedException("Not your patient");
        }
    }

    /** Doctor may delete only reviews written about them. */
    public Review reviewForDoctor(UUID reviewId, String username) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        User owner = review.getDoctor() != null ? review.getDoctor().getUser() : null;
        requireSameUser(owner, username);
        return review;
    }

    private Appointment loadAppointment(UUID appointmentId) {
        return appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
    }

    private static void requireSameUser(User owner, String username) {
        if (owner == null || username == null || !username.equals(owner.getUsername())) {
            throw new AccessDeniedException("Access denied");
        }
    }
}
