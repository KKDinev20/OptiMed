package com.optimed.web;

import com.optimed.client.NotificationClient;
import com.optimed.dto.EditDoctorRequest;
import com.optimed.dto.NotificationRequest;
import com.optimed.entity.*;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.entity.enums.Specialization;
import com.optimed.mapper.DoctorMapper;
import com.optimed.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.CollectionModel;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Controller
@RequestMapping("/doctor")
@PreAuthorize("hasRole('DOCTOR')")
@RequiredArgsConstructor
public class DoctorController {

    private final AppointmentService appointmentService;
    private final DoctorService doctorService;
    private final UserService userService;
    private final MedicalRecordService medicalRecordService;
    private final PrescriptionService prescriptionService;
    private final PatientService patientService;
    private final ReviewService reviewService;
    private final NotificationClient notificationClient;
    private final AccessGuard accessGuard;

    @GetMapping("/dashboard")
    public String dashboard(Model model, @PageableDefault(size = 10, sort = "appointmentDate", direction = Sort.Direction.ASC) Pageable pageable) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof UserDetails userDetails) {
            String doctorEmail = userService.findByUsername(userDetails.getUsername()).orElseThrow().getEmail();
            String doctorName = doctorService.getDoctorFullName(userDetails.getUsername());
            model.addAttribute("doctor", doctorName);

            notificationClient.registerDoctorIfNotExists(doctorEmail);
            CollectionModel<NotificationRequest> notifications = notificationClient.getNotificationsByEmail(doctorEmail);
            model.addAttribute("recentPatients", patientService.getRecentPatients(doctorEmail));
            model.addAttribute("notifications", notifications);
        }

        model.addAttribute("cancelledAppointments", appointmentService.getCanceledAppointments());
        model.addAttribute("todaysAppointments", appointmentService.getTodaysAppointments());
        model.addAttribute("bookedAppointments", appointmentService.getBookedAppointments());

        List<Appointment> upcomingAppointments = appointmentService.getUpcomingAppointmentsForMonth();
        model.addAttribute("currentUserPage", "Dashboard");
        model.addAttribute("upcomingAppointments", upcomingAppointments);

        return "doctor/dashboard";
    }


    @GetMapping("/appointments")
    public String getDoctorAppointments(
            Model model,
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String patientName,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        String username = authentication.getName();
        DoctorProfile doctor = doctorService.findByUsername(username).orElseThrow();

        Pageable pageable = PageRequest.of(page, size);
        Page<Appointment> appointmentPage = appointmentService.searchAppointments(doctor.getId(), status, patientName, startDate, endDate, pageable);

        model.addAttribute("appointments", appointmentPage.getContent());
        model.addAttribute("totalPages", appointmentPage.getTotalPages());
        model.addAttribute("totalItems", appointmentPage.getTotalElements());
        model.addAttribute("currentUserPage", "Appointments");
        model.addAttribute("currentPage", appointmentPage.getNumber());
        model.addAttribute("pageSize", appointmentPage.getSize());

        return "doctor/appointments/list-appointments";
    }


    @PostMapping("/appointments/{appointmentId}/approve")
    public String approveAppointment(@PathVariable UUID appointmentId,
                                     Authentication authentication,
                                     RedirectAttributes redirectAttributes) {
        // Outside the try: the catch-all below would turn a 403 into a flash message.
        accessGuard.appointmentForDoctor(appointmentId, authentication.getName());
        try {
            appointmentService.approveAppointment(appointmentId);
            redirectAttributes.addFlashAttribute("success", "Appointment approved successfully.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/doctor/appointments";
    }


    @PostMapping("/appointments/{appointmentId}/reject")
    public String rejectAppointment(@PathVariable UUID appointmentId, Authentication authentication) {
        accessGuard.appointmentForDoctor(appointmentId, authentication.getName());
        appointmentService.updateAppointmentStatus(appointmentId, AppointmentStatus.CANCELED);
        return "redirect:/doctor/appointments";
    }

    @PostMapping("/appointments/{appointmentId}/cancel")
    public String cancelAppointment(@PathVariable UUID appointmentId, Authentication authentication) {
        accessGuard.appointmentForDoctor(appointmentId, authentication.getName());
        appointmentService.cancelAppointment(appointmentId);
        return "redirect:/doctor/appointments";
    }

    @GetMapping("/appointments/{appointmentId}/reschedule")
    public String showRescheduleForm(@PathVariable("appointmentId") UUID appointmentId,
                                     Model model,
                                     Authentication authentication) {
        Appointment appointment = accessGuard.appointmentForDoctor(appointmentId, authentication.getName());
        model.addAttribute("currentUserPage", "Reschedule Appointment");
        model.addAttribute("appointment", appointment);
        return "doctor/appointments/reschedule-appointment";
    }


    @PostMapping("/appointments/{appointmentId}/reschedule")
    public String rescheduleAppointment(@PathVariable UUID appointmentId,
                                        @RequestParam("newDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate newDate,
                                        @RequestParam("newTime") @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime newTime,
                                        Authentication authentication) {
        accessGuard.appointmentForDoctor(appointmentId, authentication.getName());
        appointmentService.rescheduleAppointment(appointmentId, newDate, newTime);
        return "redirect:/doctor/appointments";
    }

    @GetMapping("/appointments/{appointmentId}")
    public String getAppointmentDetails(@PathVariable UUID appointmentId, Model model, Authentication authentication) {
        model.addAttribute("currentUserPage", "Appointment details");

        try {
            Appointment appointment = accessGuard.appointmentForDoctor(appointmentId, authentication.getName());
            model.addAttribute("appointment", appointment);
            return "doctor/appointments/appointment-details";
        } catch (AccessDeniedException e) {
            // Must not fall into the catch-all below, or a 403 turns into an error page.
            throw e;
        } catch (NoSuchElementException | ResponseStatusException e) {
            model.addAttribute("error", "Appointment not found.");
            return "error/error";
        } catch (Exception e) {
            model.addAttribute("error", "An unexpected error occurred.");
            return "error/error";
        }
    }


    @GetMapping("/settings")
    public String getDoctorSettings(Model model, @AuthenticationPrincipal UserDetails userDetails) {
        DoctorProfile doctorProfile = doctorService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Doctor not found"));

        EditDoctorRequest editDoctorRequest = DoctorMapper.mapToEditDoctorRequest(doctorProfile);

        model.addAttribute("doctor", editDoctorRequest);
        model.addAttribute("availableDays", editDoctorRequest.getAvailableDays());
        model.addAttribute("availableTimeSlots", editDoctorRequest.getAvailableTimeSlots());
        model.addAttribute("currentUserPage", "Settings");
        model.addAttribute("specializations", Specialization.values());

        return "doctor/settings";
    }

    @PostMapping("/settings")
    public String completeDoctorProfile(
            @ModelAttribute EditDoctorRequest editDoctorRequest,
            @RequestParam(value = "avatarFile", required = false) MultipartFile avatarFile,
            @AuthenticationPrincipal UserDetails userDetails) {

        if (avatarFile != null && !avatarFile.isEmpty()) {
            String imageUrl = userService.storeImage(avatarFile);
            editDoctorRequest.setAvatarUrl(imageUrl);
        } else {
            editDoctorRequest.setAvatarUrl("/dashboard/img/default.png");
        }

        doctorService.updateDoctorProfile(userDetails.getUsername(), editDoctorRequest);
        return "redirect:/doctor/dashboard";
    }


    @GetMapping("/patient/{id}")
    public String viewPatientDetails(@PathVariable UUID id, Model model, Authentication authentication) {
        String username = authentication.getName();
        accessGuard.requireDoctorTreatsPatient(id, username);
        PatientProfile patient = patientService.getPatientById(id);
        DoctorProfile doctor = doctorService.findByUsername(username).orElseThrow();
        List<Prescription> prescriptions = prescriptionService.getPrescriptionsForPatient(id);
        List<MedicalRecord> records = medicalRecordService.getRecordsForPatient(id);
        model.addAttribute("currentUserPage", "Patients");
        model.addAttribute("patient", patient);
        model.addAttribute("doctor", doctor);
        model.addAttribute("prescriptions", prescriptions);
        model.addAttribute("medicalRecords", records);
        return "doctor/patients/patient-details";
    }


    @GetMapping("/patients")
    public String getDoctorPatients(Model model, Authentication authentication) {
        String username = authentication.getName();
        DoctorProfile doctor = doctorService.findByUsername(username).orElseThrow();
        List<PatientProfile> patients = appointmentService.getPatientsByDoctor(doctor.getId());
        model.addAttribute("patients", patients);
        model.addAttribute("currentUserPage", "Patients");

        return "doctor/patients/patient-list";
    }

    @GetMapping("/reviews")
    public String viewDoctorReviews(Model model, Authentication authentication) {
        String username = authentication.getName();
        DoctorProfile doctor = doctorService.findByUsername(username).orElseThrow();

        List<Review> reviews = reviewService.getDoctorReviews(doctor.getId());

        model.addAttribute("reviews", reviews);
        return "doctor/reviews";
    }


    @PostMapping("/reviews/delete/{reviewId}")
    public String deleteReview(@PathVariable UUID reviewId,
                               Authentication authentication,
                               RedirectAttributes redirectAttrs) {
        accessGuard.reviewForDoctor(reviewId, authentication.getName());
        reviewService.deleteReview(reviewId);
        redirectAttrs.addFlashAttribute("success", "Review deleted successfully.");
        return "redirect:/doctor/reviews";
    }

}