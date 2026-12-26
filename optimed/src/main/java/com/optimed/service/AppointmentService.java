package com.optimed.service;

import com.optimed.client.NotificationClient;
import com.optimed.dto.AppointmentRequest;
import com.optimed.entity.Appointment;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.exception.BookingConflictException;
import com.optimed.exception.NotFoundException;
import com.optimed.repository.AppointmentRepository;
import com.optimed.repository.DoctorRepository;
import com.optimed.repository.PatientRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final NotificationClient notificationClient;

    public long countAppointments() {
        return appointmentRepository.count();
    }

    public Page<Appointment> getAppointmentsByPatientId(UUID patientId, Pageable pageable,
                                                        String doctorName,
                                                        AppointmentStatus status,
                                                        LocalDate startDate,
                                                        LocalDate endDate) {

        return appointmentRepository.findAppointmentsByFilters(patientId, doctorName, status, startDate, endDate, pageable);
    }


    public long countAppointmentsByStatus(AppointmentStatus status) {
        return appointmentRepository.countByStatus(status);
    }

    public Page<Appointment> getAllAppointments(Pageable pageable) {
        return appointmentRepository.findAll(pageable);
    }

    public Map<String, Long> countAppointmentsByStatus() {
        return Map.of(
                "Canceled", countAppointmentsByStatus(AppointmentStatus.CANCELED),
                "Booked", countAppointmentsByStatus(AppointmentStatus.BOOKED),
                "Confirmed", countAppointmentsByStatus(AppointmentStatus.CONFIRMED)
        );
    }

    /**
     * Books an appointment after three checks, in this order:
     * the doctor and patient exist, the time is inside one of the doctor's
     * time slots, and the doctor has no other (non-cancelled) appointment then.
     */
    public void createAppointment(AppointmentRequest request) {
        DoctorProfile doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new NotFoundException("Doctor not found."));
        PatientProfile patient = patientRepository.findById(request.getPatientId())
                .orElseThrow(() -> new NotFoundException("Patient not found."));

        LocalTime time = request.getAppointmentTime();
        boolean insideWorkingHours = doctor.getAvailableTimeSlots().stream()
                .anyMatch(slot -> !time.isBefore(slot.getStartTime()) && !time.isAfter(slot.getEndTime()));
        if (!insideWorkingHours) {
            throw new BookingConflictException("The selected time slot is not available for this doctor.");
        }

        boolean alreadyBooked = appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                doctor.getId(), request.getAppointmentDate(), time, AppointmentStatus.CANCELED);
        if (alreadyBooked) {
            throw new BookingConflictException("This doctor is already booked at the selected date and time.");
        }

        LocalDateTime cancellationDeadline = LocalDateTime.of(request.getAppointmentDate(), request.getAppointmentTime()).minusHours(24);

        Appointment appointment = Appointment.builder()
                .doctor(doctor)
                .patient(patient)
                .appointmentDate(request.getAppointmentDate())
                .appointmentTime(request.getAppointmentTime())
                .cancellationDeadline(cancellationDeadline)
                .reason(request.getReason())
                .status(AppointmentStatus.BOOKED)
                .build();

        appointmentRepository.save(appointment);
    }

    public Appointment getNextAppointment(UUID patientId) {
        return appointmentRepository.findTopByPatientIdOrderByAppointmentDateAsc(patientId);
    }

    public List<Appointment> getRecentAppointments(UUID patientId) {
        return appointmentRepository.findTop5ByPatientIdOrderByAppointmentDateDesc(patientId);
    }


    public long countForDoctor(UUID doctorId, AppointmentStatus status) {
        return appointmentRepository.countByDoctorIdAndStatus(doctorId, status);
    }

    public long countTodayForDoctor(UUID doctorId) {
        return appointmentRepository.countByDoctorIdAndAppointmentDate(doctorId, LocalDate.now());
    }

    public void cancelAppointment(UUID appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        appointment.setStatus(AppointmentStatus.CANCELED);
        appointmentRepository.save(appointment);

        notificationClient.sendNotification(appointment.getPatient().getEmail(),
                "Your appointment on " + appointment.getAppointmentDate() + " has been canceled.");

        notificationClient.sendNotification(appointment.getDoctor().getUser().getEmail(),
                "An appointment on " + appointment.getAppointmentDate() + " with patient " + appointment.getPatient().getFullName() + " has been canceled.");
    }


    public void rescheduleAppointment(UUID appointmentId, LocalDate newDate, LocalTime newTime) {
        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        appointment.setAppointmentDate(newDate);
        appointment.setAppointmentTime(newTime);
        appointment.setStatus(AppointmentStatus.RESCHEDULED);

        notificationClient.sendNotification(
                appointment.getDoctor().getEmail(),
                "Your appointment with " + appointment.getPatient().getFullName() + " has been rescheduled to " + newDate + " at " + newTime + "."
        );

        appointmentRepository.save(appointment);
    }

    public void approveAppointment(UUID appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NoSuchElementException("Appointment not found"));

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new IllegalStateException("Only pending appointments can be approved.");
        }

        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointmentRepository.save(appointment);
    }

    /** Number of days ahead the doctor dashboard looks for upcoming appointments. */
    public static final int UPCOMING_DAYS = 7;

    /** The doctor's non-cancelled appointments from today through the next {@link #UPCOMING_DAYS} days. */
    public List<Appointment> getUpcomingAppointmentsForDoctor(UUID doctorId) {
        LocalDate today = LocalDate.now();
        return appointmentRepository.findByDoctorIdAndAppointmentDateBetweenAndStatusNotOrderByAppointmentDateAscAppointmentTimeAsc(
                doctorId, today, today.plusDays(UPCOMING_DAYS), AppointmentStatus.CANCELED);
    }

    public Page<Appointment> searchAppointments(UUID doctorId, AppointmentStatus status, String patientName, LocalDate startDate, LocalDate endDate, Pageable pageable) {
        return appointmentRepository.searchAppointments(doctorId, status, patientName, startDate, endDate, pageable);
    }

    @Scheduled(cron = "0 0 8 * * ?")
    public void notifyDoctorsAboutUpcomingAppointments() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        List<Appointment> upcomingAppointments = appointmentRepository.findByAppointmentDateBetween(
                tomorrow,
                tomorrow
        );

        for (Appointment appointment : upcomingAppointments) {
            notificationClient.sendNotification(
                    appointment.getDoctor().getEmail(),
                    "Reminder: You have an appointment with " + appointment.getPatient().getFullName() +
                            " on " + appointment.getAppointmentDate()
            );
        }
    }


    public List<Appointment> getRecentAppointments() {
        return appointmentRepository.findTop3ByOrderByIdDesc();
    }

    public void updateAppointmentStatus(UUID appointmentId, AppointmentStatus status) {
        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        appointment.setStatus(status);
        appointmentRepository.save(appointment);
    }

    public List<PatientProfile> getPatientsByDoctor(UUID doctorId) {
        return appointmentRepository.findPatientsByDoctor(doctorId);
    }

    public Appointment getAppointmentById(UUID appointmentId) {
        return appointmentRepository.findById(appointmentId).orElseThrow();
    }

    public void deleteAppointment(UUID appointmentId) {
        appointmentRepository.deleteById(appointmentId);
    }
}
