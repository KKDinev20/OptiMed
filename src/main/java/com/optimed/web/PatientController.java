package com.optimed.web;

import com.optimed.client.NotificationClient;
import com.optimed.dto.AppointmentRequest;
import com.optimed.dto.DoctorRequest;
import com.optimed.dto.EditPatientRequest;
import com.optimed.dto.RescheduleRequest;
import com.optimed.entity.Appointment;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.TimeSlot;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.entity.enums.Specialization;
import com.optimed.exception.BookingConflictException;
import com.optimed.exception.NotFoundException;
import com.optimed.mapper.DoctorMapper;
import com.optimed.mapper.PatientMapper;
import com.optimed.service.AccessGuard;
import com.optimed.service.AppointmentService;
import com.optimed.service.DoctorProfileService;
import com.optimed.service.DoctorService;
import com.optimed.service.MedicalRecordService;
import com.optimed.service.PatientService;
import com.optimed.service.PrescriptionService;
import com.optimed.service.ReviewService;
import com.optimed.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pages for the logged-in patient.
 * Every route that takes an appointment id checks ownership through {@link AccessGuard} first.
 * Not found (404) and not yours (403) are handled by GlobalExceptionHandler.
 */
@Controller
@RequestMapping("/patient")
@PreAuthorize("hasRole('PATIENT')")
@RequiredArgsConstructor
public class PatientController {

    private final AppointmentService appointmentService;
    private final DoctorProfileService doctorProfileService;
    private final UserService userService;
    private final MedicalRecordService medicalRecordService;
    private final DoctorService doctorService;
    private final ReviewService reviewService;
    private final NotificationClient notificationClient;
    private final PrescriptionService prescriptionService;
    private final PatientService patientService;
    private final AccessGuard accessGuard;

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        PatientProfile patient = patientService.getByUsername(principal.getName());
        UUID patientId = patient.getId();
        Appointment nextAppointment = appointmentService.getNextAppointment(patientId);

        model.addAttribute("patient", patient);
        model.addAttribute("patientId", patientId);
        model.addAttribute("notifications", notificationClient.getNotificationsByEmail(patient.getUser().getEmail()).getContent());
        model.addAttribute("prescriptions", prescriptionService.getPrescriptionsForPatient(patientId));
        model.addAttribute("medicalRecords", medicalRecordService.getRecordsForPatient(patientId));
        model.addAttribute("nextAppointment", nextAppointment != null ? nextAppointment : new Appointment());
        model.addAttribute("recentAppointments", appointmentService.getRecentAppointments(patientId));
        model.addAttribute("currentUserPage", "Dashboard");
        return "patient/dashboard";
    }

    // ---- Booking -------------------------------------------------------------

    @GetMapping("/appointments/new")
    public String showAppointmentForm(@RequestParam(required = false) UUID doctorId, Model model) {
        model.addAttribute("appointmentRequest", new AppointmentRequest());
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("availableTimeSlots", new ArrayList<>());
        model.addAttribute("currentUserPage", "Add Appointment");

        if (doctorId != null) {
            DoctorProfile doctor = doctorService.getById(doctorId);
            model.addAttribute("availableDays", doctor.getAvailableDays());
            model.addAttribute("availableTimeSlots", doctor.getAvailableTimeSlots());
        }
        return "patient/appointments/create";
    }

    @PostMapping("/appointments")
    public String addAppointment(@Valid @ModelAttribute AppointmentRequest request,
                                 BindingResult bindingResult,
                                 Principal principal,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return showAppointmentFormWithError(model, request, firstErrorMessage(bindingResult));
        }

        request.setPatientId(patientService.getByUsername(principal.getName()).getId());

        // All availability checks live in AppointmentService.createAppointment.
        try {
            appointmentService.createAppointment(request);
        } catch (BookingConflictException | NotFoundException e) {
            return showAppointmentFormWithError(model, request, e.getMessage());
        }

        redirectAttributes.addFlashAttribute("success", "Appointment created successfully.");
        return "redirect:/patient/appointments";
    }

    @GetMapping("/doctors/{specialization}")
    @ResponseBody
    public List<DoctorRequest> getDoctorsBySpecialization(@PathVariable Specialization specialization) {
        return doctorProfileService.findDoctorsBySpecialization(specialization).stream()
                .map(DoctorMapper::mapToDoctorRequest)
                .toList();
    }

    @GetMapping("/doctor/{doctorId}/available-time-slots")
    @ResponseBody
    public List<TimeSlot> getDoctorAvailableTimeSlots(@PathVariable UUID doctorId) {
        return doctorService.getById(doctorId).getAvailableTimeSlots();
    }

    // ---- My appointments -----------------------------------------------------

    @GetMapping("/appointments")
    public String getPatientAppointments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String doctorName,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            Model model,
            Principal principal) {

        UUID patientId = patientService.getByUsername(principal.getName()).getId();
        Page<Appointment> appointments = appointmentService.getAppointmentsByPatientId(
                patientId, PageRequest.of(page, size), doctorName, status, startDate, endDate);

        model.addAttribute("appointments", appointments);
        model.addAttribute("patientId", patientId);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", appointments.getTotalPages());
        model.addAttribute("size", size);
        model.addAttribute("currentUserPage", "My Appointments");
        return "patient/appointments/list-appointments";
    }

    @GetMapping("/appointments/{appointmentId}")
    public String getAppointmentDetails(@PathVariable UUID appointmentId, Model model, Principal principal) {
        model.addAttribute("appointment", accessGuard.appointmentForPatient(appointmentId, principal.getName()));
        model.addAttribute("currentUserPage", "Appointment details");
        return "patient/appointments/appointment-details";
    }

    @PostMapping("/cancel-appointment/{appointmentId}")
    public String cancelAppointment(@PathVariable UUID appointmentId,
                                    Principal principal,
                                    RedirectAttributes redirectAttributes) {
        accessGuard.appointmentForPatient(appointmentId, principal.getName());
        appointmentService.cancelAppointment(appointmentId);
        redirectAttributes.addFlashAttribute("success", "Appointment canceled successfully.");
        return "redirect:/patient/appointments";
    }

    @GetMapping("/appointments/{appointmentId}/reschedule")
    public String showRescheduleForm(@PathVariable UUID appointmentId, Model model, Principal principal) {
        Appointment appointment = accessGuard.appointmentForPatient(appointmentId, principal.getName());
        return showRescheduleForm(model, appointment, null);
    }

    @PostMapping("/appointments/{appointmentId}/reschedule")
    public String rescheduleAppointment(@PathVariable UUID appointmentId,
                                        @Valid @ModelAttribute RescheduleRequest reschedule,
                                        BindingResult bindingResult,
                                        Principal principal,
                                        Model model) {
        Appointment appointment = accessGuard.appointmentForPatient(appointmentId, principal.getName());

        if (bindingResult.hasErrors()) {
            return showRescheduleForm(model, appointment, firstErrorMessage(bindingResult));
        }

        appointmentService.rescheduleAppointment(appointmentId, reschedule.getNewDate(), reschedule.getNewTime());
        return "redirect:/patient/appointments";
    }

    // ---- Doctors, history, settings ------------------------------------------

    @GetMapping("/doctor")
    public String listAvailableDoctors(@RequestParam(required = false) Specialization specialization,
                                       @RequestParam(required = false) Integer minReviews,
                                       Model model) {
        model.addAttribute("doctors", doctorProfileService.findDoctors(specialization, minReviews));
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("currentUserPage", "Available Doctors");
        return "patient/doctor/doctor-list";
    }

    @GetMapping("/doctor/{doctorId}")
    public String viewDoctorDetails(@PathVariable UUID doctorId, Model model, Principal principal) {
        model.addAttribute("doctor", doctorService.getById(doctorId));
        model.addAttribute("reviews", reviewService.getDoctorReviews(doctorId));
        model.addAttribute("patient", patientService.getByUsername(principal.getName()));
        model.addAttribute("currentUserPage", "Doctor Details");
        return "patient/doctor/doctor-details";
    }

    @GetMapping("/medical-history")
    public String listMedicalHistory(Model model, Principal principal) {
        UUID patientId = patientService.getByUsername(principal.getName()).getId();

        model.addAttribute("prescriptions", prescriptionService.getPrescriptionsForPatient(patientId));
        model.addAttribute("medicalRecords", medicalRecordService.getRecordsForPatient(patientId));
        model.addAttribute("currentUserPage", "Medical History");
        return "patient/medical-history";
    }

    @GetMapping("/settings")
    public String getPatientSettings(Model model, Principal principal) {
        EditPatientRequest settings = PatientMapper.mapToEditPatient(patientService.getByUsername(principal.getName()));

        model.addAttribute("patient", settings);
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("currentUserPage", "Settings");
        return "patient/settings";
    }

    @PostMapping("/settings")
    public String updatePatientSettings(@ModelAttribute EditPatientRequest editPatientRequest,
                                        @RequestParam(required = false) MultipartFile avatarFile,
                                        Principal principal) {
        // null when no new photo was uploaded, so the current one is kept
        editPatientRequest.setAvatarUrl(userService.storeImage(avatarFile));
        patientService.updatePatientProfile(principal.getName(), editPatientRequest);
        return "redirect:/patient/dashboard";
    }

    // ---- Helpers -------------------------------------------------------------

    private String showAppointmentFormWithError(Model model, AppointmentRequest request, String error) {
        model.addAttribute("error", error);
        model.addAttribute("specializations", Specialization.values());
        if (request.getSpecialization() != null) {
            model.addAttribute("doctors", doctorProfileService.findDoctorsBySpecialization(request.getSpecialization()));
        }
        model.addAttribute("currentUserPage", "Add Appointment");
        return "patient/appointments/create";
    }

    private String showRescheduleForm(Model model, Appointment appointment, String error) {
        model.addAttribute("appointment", appointment);
        if (error != null) {
            model.addAttribute("error", error);
        }
        model.addAttribute("currentUserPage", "Reschedule");
        return "patient/appointments/reschedule-appointment";
    }

    /** The message of the first validation error, or a generic one if a value couldn't be converted (e.g. a bad date). */
    private static String firstErrorMessage(BindingResult bindingResult) {
        FieldError fieldError = bindingResult.getFieldError();
        if (fieldError != null && !fieldError.isBindingFailure()) {
            return fieldError.getDefaultMessage();
        }
        return "Please check the form and try again.";
    }
}
