package com.optimed.web;

import com.optimed.client.NotificationClient;
import com.optimed.dto.EditDoctorRequest;
import com.optimed.entity.Appointment;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.entity.enums.Specialization;
import com.optimed.mapper.DoctorMapper;
import com.optimed.service.AccessGuard;
import com.optimed.service.AppointmentService;
import com.optimed.service.DoctorService;
import com.optimed.service.MedicalRecordService;
import com.optimed.service.PatientService;
import com.optimed.service.PrescriptionService;
import com.optimed.service.ReviewService;
import com.optimed.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Pages for the logged-in doctor.
 * Every route that takes an appointment, patient or review id checks ownership through
 * {@link AccessGuard} first. Not found (404) and not yours (403) are handled by GlobalExceptionHandler.
 */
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
    public String dashboard(Model model, Principal principal) {
        DoctorProfile doctor = doctorService.getByUsername(principal.getName());
        UUID doctorId = doctor.getId();
        String doctorEmail = doctor.getUser().getEmail();

        notificationClient.registerDoctorIfNotExists(doctorEmail);

        model.addAttribute("doctor", doctor.getFullName());
        // The sidebar needs a plain collection (isEmpty, size), not the HATEOAS wrapper.
        model.addAttribute("notifications", notificationClient.getNotificationsByEmail(doctorEmail).getContent());
        model.addAttribute("recentPatients", patientService.getRecentPatients(doctorEmail));
        model.addAttribute("cancelledAppointments", appointmentService.countForDoctor(doctorId, AppointmentStatus.CANCELED));
        model.addAttribute("bookedAppointments", appointmentService.countForDoctor(doctorId, AppointmentStatus.BOOKED));
        model.addAttribute("todaysAppointments", appointmentService.countTodayForDoctor(doctorId));
        model.addAttribute("upcomingAppointments", appointmentService.getUpcomingAppointmentsForDoctor(doctorId));
        model.addAttribute("currentUserPage", "Dashboard");
        return "doctor/dashboard";
    }

    @GetMapping("/appointments")
    public String getDoctorAppointments(
            Model model,
            Principal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String patientName,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        DoctorProfile doctor = doctorService.getByUsername(principal.getName());
        Page<Appointment> appointmentPage = appointmentService.searchAppointments(
                doctor.getId(), status, patientName, startDate, endDate, PageRequest.of(page, size));

        model.addAttribute("appointments", appointmentPage.getContent());
        model.addAttribute("totalPages", appointmentPage.getTotalPages());
        model.addAttribute("totalItems", appointmentPage.getTotalElements());
        model.addAttribute("currentPage", appointmentPage.getNumber());
        model.addAttribute("pageSize", appointmentPage.getSize());
        model.addAttribute("currentUserPage", "Appointments");
        return "doctor/appointments/list-appointments";
    }

    @PostMapping("/appointments/{appointmentId}/approve")
    public String approveAppointment(@PathVariable UUID appointmentId,
                                     Principal principal,
                                     RedirectAttributes redirectAttributes) {
        // Outside the try: the catch below would turn a 403 into a flash message.
        accessGuard.appointmentForDoctor(appointmentId, principal.getName());
        try {
            appointmentService.approveAppointment(appointmentId);
            redirectAttributes.addFlashAttribute("success", "Appointment approved successfully.");
        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/doctor/appointments";
    }

    @PostMapping("/appointments/{appointmentId}/reject")
    public String rejectAppointment(@PathVariable UUID appointmentId, Principal principal) {
        accessGuard.appointmentForDoctor(appointmentId, principal.getName());
        appointmentService.updateAppointmentStatus(appointmentId, AppointmentStatus.CANCELED);
        return "redirect:/doctor/appointments";
    }

    @PostMapping("/appointments/{appointmentId}/cancel")
    public String cancelAppointment(@PathVariable UUID appointmentId, Principal principal) {
        accessGuard.appointmentForDoctor(appointmentId, principal.getName());
        appointmentService.cancelAppointment(appointmentId);
        return "redirect:/doctor/appointments";
    }

    @GetMapping("/appointments/{appointmentId}/reschedule")
    public String showRescheduleForm(@PathVariable UUID appointmentId, Model model, Principal principal) {
        model.addAttribute("appointment", accessGuard.appointmentForDoctor(appointmentId, principal.getName()));
        model.addAttribute("currentUserPage", "Reschedule Appointment");
        return "doctor/appointments/reschedule-appointment";
    }

    @PostMapping("/appointments/{appointmentId}/reschedule")
    public String rescheduleAppointment(@PathVariable UUID appointmentId,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate newDate,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime newTime,
                                        Principal principal) {
        accessGuard.appointmentForDoctor(appointmentId, principal.getName());
        appointmentService.rescheduleAppointment(appointmentId, newDate, newTime);
        return "redirect:/doctor/appointments";
    }

    @GetMapping("/appointments/{appointmentId}")
    public String getAppointmentDetails(@PathVariable UUID appointmentId, Model model, Principal principal) {
        model.addAttribute("appointment", accessGuard.appointmentForDoctor(appointmentId, principal.getName()));
        model.addAttribute("currentUserPage", "Appointment details");
        return "doctor/appointments/appointment-details";
    }

    @GetMapping("/settings")
    public String getDoctorSettings(Model model, Principal principal) {
        EditDoctorRequest settings = DoctorMapper.mapToEditDoctorRequest(doctorService.getByUsername(principal.getName()));

        model.addAttribute("doctor", settings);
        model.addAttribute("availableDays", settings.getAvailableDays());
        model.addAttribute("availableTimeSlots", settings.getAvailableTimeSlots());
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("currentUserPage", "Settings");
        return "doctor/settings";
    }

    @PostMapping("/settings")
    public String updateDoctorSettings(@ModelAttribute EditDoctorRequest editDoctorRequest,
                                       @RequestParam(required = false) MultipartFile avatarFile,
                                       Principal principal) {
        // null when no new photo was uploaded, so the current one is kept
        editDoctorRequest.setAvatarUrl(userService.storeImage(avatarFile));
        doctorService.updateDoctorProfile(principal.getName(), editDoctorRequest);
        return "redirect:/doctor/dashboard";
    }

    @GetMapping("/patient/{id}")
    public String viewPatientDetails(@PathVariable UUID id, Model model, Principal principal) {
        accessGuard.requireDoctorTreatsPatient(id, principal.getName());

        model.addAttribute("patient", patientService.getPatientById(id));
        model.addAttribute("prescriptions", prescriptionService.getPrescriptionsForPatient(id));
        model.addAttribute("medicalRecords", medicalRecordService.getRecordsForPatient(id));
        model.addAttribute("currentUserPage", "Patients");
        return "doctor/patients/patient-details";
    }

    @GetMapping("/patients")
    public String getDoctorPatients(Model model, Principal principal) {
        DoctorProfile doctor = doctorService.getByUsername(principal.getName());
        model.addAttribute("patients", appointmentService.getPatientsByDoctor(doctor.getId()));
        model.addAttribute("currentUserPage", "Patients");
        return "doctor/patients/patient-list";
    }

    @GetMapping("/reviews")
    public String viewDoctorReviews(Model model, Principal principal) {
        DoctorProfile doctor = doctorService.getByUsername(principal.getName());
        model.addAttribute("reviews", reviewService.getDoctorReviews(doctor.getId()));
        model.addAttribute("currentUserPage", "Reviews");
        return "doctor/reviews";
    }

    @PostMapping("/reviews/delete/{reviewId}")
    public String deleteReview(@PathVariable UUID reviewId, Principal principal, RedirectAttributes redirectAttributes) {
        accessGuard.reviewForDoctor(reviewId, principal.getName());
        reviewService.deleteReview(reviewId);
        redirectAttributes.addFlashAttribute("success", "Review deleted successfully.");
        return "redirect:/doctor/reviews";
    }
}
