package com.optimed.web;

import com.optimed.client.NotificationClient;
import com.optimed.dto.AppointmentRequest;
import com.optimed.dto.DoctorRequest;
import com.optimed.dto.EditPatientRequest;
import com.optimed.dto.NotificationRequest;
import com.optimed.dto.RescheduleRequest;
import com.optimed.entity.*;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.entity.enums.Specialization;
import com.optimed.exception.BookingConflictException;
import com.optimed.exception.NotFoundException;
import com.optimed.mapper.PatientMapper;
import com.optimed.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.CollectionModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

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

    @GetMapping("/appointments/new")
    public String showAppointmentForm(@RequestParam(required = false) UUID doctorId, Model model) {
        model.addAttribute("appointmentRequest", new AppointmentRequest());
        model.addAttribute("currentUserPage", "Add Appointment");
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("availableTimeSlots", new ArrayList<>());

        if (doctorId != null) {
            DoctorProfile doctorProfile = doctorService.getById(doctorId);
            if (doctorProfile != null) {
                model.addAttribute("availableDays", doctorProfile.getAvailableDays());
                model.addAttribute("availableTimeSlots", doctorProfile.getAvailableTimeSlots());
            } else {
                model.addAttribute("error", "Doctor not found.");
            }
        }

        return "patient/appointments/create";
    }


    @PostMapping("/appointments")
    public String addAppointment(@Valid @ModelAttribute AppointmentRequest request,
                                 BindingResult bindingResult,
                                 Authentication authentication,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return showAppointmentFormWithError(model, request, firstErrorMessage(bindingResult));
        }

        PatientProfile patient = patientService.getPatientByUsername(authentication.getName())
                .orElseThrow(() -> new NotFoundException("Patient not found."));
        request.setPatientId(patient.getId());

        // All availability checks live in AppointmentService.createAppointment.
        try {
            appointmentService.createAppointment(request);
        } catch (BookingConflictException | NotFoundException e) {
            return showAppointmentFormWithError(model, request, e.getMessage());
        }

        redirectAttributes.addFlashAttribute("success", "Appointment created successfully.");
        return "redirect:/patient/appointments";
    }

    private String showAppointmentFormWithError(Model model, AppointmentRequest request, String error) {
        model.addAttribute("error", error);
        model.addAttribute("currentUserPage", "Add Appointment");
        model.addAttribute("specializations", Specialization.values());
        if (request.getSpecialization() != null) {
            model.addAttribute("doctors", doctorProfileService.findDoctorsBySpecialization(request.getSpecialization()));
        }
        return "patient/appointments/create";
    }

    /** The message of the first validation error, or a generic one if a value couldn't be converted (e.g. a bad date). */
    private static String firstErrorMessage(BindingResult bindingResult) {
        FieldError fieldError = bindingResult.getFieldError();
        if (fieldError != null && !fieldError.isBindingFailure()) {
            return fieldError.getDefaultMessage();
        }
        return "Please check the form and try again.";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        PatientProfile patient = patientService.findByUser(user).orElseThrow();

        String email = user.getEmail();
        model.addAttribute("currentUserPage", "Dashboard");
        model.addAttribute("patientId", patient.getId());

        CollectionModel<NotificationRequest> notifications = notificationClient.getNotificationsByEmail(email);
        List<Prescription> prescriptions = prescriptionService.getPrescriptionsForPatient(patient.getId());
        List<MedicalRecord> records = medicalRecordService.getRecordsForPatient(patient.getId());

        Appointment nextAppointment = appointmentService.getNextAppointment(patient.getId());
        List<Appointment> recentAppointments = appointmentService.getRecentAppointments(patient.getId());

        model.addAttribute("prescriptions", prescriptions);
        model.addAttribute("medicalRecords", records);
        model.addAttribute("notifications", notifications.getContent());

        model.addAttribute("nextAppointment", nextAppointment != null ? nextAppointment : new Appointment());
        model.addAttribute("recentAppointments", recentAppointments);
        model.addAttribute("patient", patient);

        return "patient/dashboard";
    }

    @GetMapping("/doctors/{specialization}")
    @ResponseBody
    public List<DoctorRequest> getDoctorsBySpecialization(@PathVariable Specialization specialization) {
        List<DoctorProfile> doctors = doctorProfileService.findDoctorsBySpecialization(specialization);
        return doctors.stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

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

        User user = userService.findByUsername(principal.getName()).orElseThrow();
        PatientProfile patient = patientService.findByUser(user).orElseThrow();
        UUID patientId = patient.getId();

        Pageable pageable = PageRequest.of(page, size);
        Page<Appointment> appointments = appointmentService.getAppointmentsByPatientId(patientId, pageable, doctorName, status, startDate, endDate);

        model.addAttribute("appointments", appointments);
        model.addAttribute("patientId", patientId);
        model.addAttribute("currentPage", page);
        model.addAttribute("currentUserPage", "My Appointments");
        model.addAttribute("totalPages", appointments.getTotalPages());
        model.addAttribute("size", size);

        return "patient/appointments/list-appointments";
    }

    @PostMapping("/cancel-appointment/{appointmentId}")
    public String cancelAppointment(@PathVariable UUID appointmentId,
                                    Principal principal,
                                    RedirectAttributes redirectAttrs) {
        accessGuard.appointmentForPatient(appointmentId, principal.getName());
        appointmentService.cancelAppointment(appointmentId);
        redirectAttrs.addFlashAttribute("success", "Appointment canceled successfully.");
        return "redirect:/patient/appointments";
    }

    @GetMapping("/appointments/{appointmentId}/reschedule")
    public String showRescheduleForm(@PathVariable("appointmentId") UUID appointmentId,
                                     Model model,
                                     Principal principal) {
        Appointment appointment = accessGuard.appointmentForPatient(appointmentId, principal.getName());

        model.addAttribute("currentUserPage", "Reschedule");
        model.addAttribute("appointment", appointment);
        return "patient/appointments/reschedule-appointment";
    }

    @GetMapping("/settings")
    public String getPatientSettings(Model model, @AuthenticationPrincipal UserDetails userDetails) {
        PatientProfile patientProfile = patientService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new NotFoundException("Patient not found"));

        EditPatientRequest editPatientRequest = PatientMapper.mapToEditPatient(patientProfile);

        model.addAttribute("patient", editPatientRequest);
        model.addAttribute("currentUserPage", "Settings");

        model.addAttribute("specializations", Specialization.values());

        return "patient/settings";
    }

    @GetMapping("/doctor/{doctorId}/available-time-slots")
    @ResponseBody
    @PreAuthorize("hasRole('PATIENT')")
    public List<TimeSlot> getDoctorAvailableTimeSlots(@PathVariable UUID doctorId) {
        DoctorProfile doctorProfile = doctorService.getById(doctorId);
        if (doctorProfile == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found");
        }

        return doctorProfile.getAvailableTimeSlots();
    }


    @PostMapping("/settings")
    public String completePatientProfile(
            @ModelAttribute EditPatientRequest editPatientRequest,
            @RequestParam(value = "avatarFile", required = false) MultipartFile avatarFile,
            @AuthenticationPrincipal UserDetails userDetails) {

        if (avatarFile != null && !avatarFile.isEmpty()) {
            String imageUrl = userService.storeImage(avatarFile);
            editPatientRequest.setAvatarUrl(imageUrl);
        } else {
            editPatientRequest.setAvatarUrl("/dashboard/img/default.png");
        }

        patientService.updatePatientProfile(userDetails.getUsername(), editPatientRequest);
        return "redirect:/patient/dashboard";
    }

    @GetMapping("/doctor")
    public String listAvailableDoctors(
            @RequestParam(required = false) Specialization specialization,
            @RequestParam(required = false) Integer minReviews,
            Model model) {

        List<DoctorProfile> doctors = doctorProfileService.findDoctors(specialization, minReviews);

        model.addAttribute("doctors", doctors);
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("currentUserPage", "Available Doctors");

        return "patient/doctor/doctor-list";
    }


    @GetMapping("/doctor/{doctorId}")
    public String viewDoctorDetails(@PathVariable UUID doctorId, Model model, Principal principal) {
        DoctorProfile doctor = doctorProfileService.getDoctorById(doctorId);
        if (doctor == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found");
        }
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        PatientProfile patient = patientService.findByUser(user).orElseThrow();
        List<Review> reviews = reviewService.getDoctorReviews(doctorId);
        model.addAttribute("doctor", doctor);
        model.addAttribute("reviews", reviews);
        model.addAttribute("currentUserPage", "Doctor Details");
        model.addAttribute("patient", patient);
        return "patient/doctor/doctor-details";
    }

    @PostMapping("/appointments/{appointmentId}/reschedule")
    public String rescheduleAppointment(@PathVariable UUID appointmentId,
                                        @Valid @ModelAttribute RescheduleRequest reschedule,
                                        BindingResult bindingResult,
                                        Principal principal,
                                        Model model) {
        Appointment appointment = accessGuard.appointmentForPatient(appointmentId, principal.getName());

        if (bindingResult.hasErrors()) {
            model.addAttribute("currentUserPage", "Reschedule");
            model.addAttribute("appointment", appointment);
            model.addAttribute("error", firstErrorMessage(bindingResult));
            return "patient/appointments/reschedule-appointment";
        }

        appointmentService.rescheduleAppointment(appointmentId, reschedule.getNewDate(), reschedule.getNewTime());
        return "redirect:/patient/appointments";
    }

    @GetMapping("/appointments/{appointmentId}")
    public String getAppointmentDetails(@PathVariable UUID appointmentId, Model model, Principal principal) {
        Appointment appointment = accessGuard.appointmentForPatient(appointmentId, principal.getName());
        model.addAttribute("currentUserPage", "Appointment details");
        model.addAttribute("appointment", appointment);
        return "patient/appointments/appointment-details";
    }

    @GetMapping("/medical-history")
    public String listMedicalHistory(Model model, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        PatientProfile patient = patientService.findByUser(user).orElseThrow();

        UUID patientId = patient.getId();

        List<Prescription> prescriptions = prescriptionService.getPrescriptionsForPatient(patientId);
        List<MedicalRecord> records = medicalRecordService.getRecordsForPatient(patientId);

        model.addAttribute("prescriptions", prescriptions);
        model.addAttribute("medicalRecords", records);
        model.addAttribute("currentUserPage", "Medical History");

        return "patient/medical-history";
    }

    private DoctorRequest convertToDto(DoctorProfile doctor) {
        DoctorRequest dto = new DoctorRequest();
        dto.setId(doctor.getId());
        dto.setFullName(doctor.getFullName());
        dto.setSpecialization(doctor.getSpecialization());
        dto.setExperienceYears(doctor.getExperienceYears());
        dto.setEmail(doctor.getEmail());
        dto.setGender(doctor.getGender());
        dto.setBio(doctor.getBio());
        dto.setAvailableDays(doctor.getAvailableDays());
        dto.setAvailableTimeSlots(doctor.getAvailableTimeSlots());
        dto.setContactInfo(doctor.getContactInfo());
        dto.setAvatarUrl(doctor.getAvatarUrl());
        return dto;
    }
}