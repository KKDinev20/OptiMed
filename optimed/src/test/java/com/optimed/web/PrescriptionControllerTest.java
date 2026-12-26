package com.optimed.web;

import com.optimed.TestSecurityConfig;
import com.optimed.dto.PrescriptionRequest;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.Prescription;
import com.optimed.service.AccessGuard;
import com.optimed.service.DoctorService;
import com.optimed.service.PrescriptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PrescriptionController.class)
@Import(TestSecurityConfig.class)
class PrescriptionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PrescriptionService prescriptionService;

    @MockitoBean
    private DoctorService doctorService;

    @MockitoBean
    private AccessGuard accessGuard;

    private UUID patientId;
    private DoctorProfile doctor;
    private Prescription prescription;

    @BeforeEach
    void setUp() {
        patientId = UUID.randomUUID();
        doctor = DoctorProfile.builder()
                .id(UUID.randomUUID())
                .fullName("Dr. Smith")
                .build();

        PatientProfile patient = PatientProfile.builder()
                .id(patientId)
                .fullName("Alice")
                .build();

        prescription = Prescription.builder()
                .id(UUID.randomUUID())
                .doctor(doctor)
                .patient(patient)
                .medicationDetails("Paracetamol")
                .dosageInstructions("Take 1 tablet every 8 hours")
                .dateIssued(LocalDate.now())
                .build();
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void createPrescription_usesLoggedInDoctorNotFormValue() throws Exception {
        when(doctorService.findByUsername("doctorUser")).thenReturn(Optional.of(doctor));

        mockMvc.perform(post("/doctor/prescription")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("patientId", patientId.toString())
                        .param("doctorId", UUID.randomUUID().toString()) // someone else's id: must be ignored
                        .param("medicationDetails", "Paracetamol")
                        .param("dosageInstructions", "Take 1 tablet every 8 hours"))
                .andExpect(status().isOk())
                .andExpect(content().string("Prescription saved successfully!"));

        ArgumentCaptor<PrescriptionRequest> saved = ArgumentCaptor.forClass(PrescriptionRequest.class);
        verify(prescriptionService).createPrescription(saved.capture());
        assertThat(saved.getValue().getDoctorId()).isEqualTo(doctor.getId());
        verify(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void createPrescription_rejectsMissingMedication() throws Exception {
        mockMvc.perform(post("/doctor/prescription")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("patientId", patientId.toString())
                        .param("medicationDetails", "")
                        .param("dosageInstructions", "Take 1 tablet every 8 hours"))
                .andExpect(status().isBadRequest());

        verify(prescriptionService, never()).createPrescription(any());
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void createPrescription_forbiddenForPatientDoctorDoesNotTreat() throws Exception {
        doThrow(new AccessDeniedException("Not your patient"))
                .when(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");

        mockMvc.perform(post("/doctor/prescription")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("patientId", patientId.toString())
                        .param("medicationDetails", "Paracetamol")
                        .param("dosageInstructions", "Take 1 tablet every 8 hours"))
                .andExpect(status().isForbidden());

        verify(prescriptionService, never()).createPrescription(any());
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void getPrescriptions_returnsDtosWithoutEntityRelations() throws Exception {
        when(prescriptionService.getPrescriptionsForPatient(patientId)).thenReturn(List.of(prescription));

        mockMvc.perform(get("/doctor/prescriptions/{patientId}", patientId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(1))
                .andExpect(jsonPath("$[0].medicationDetails").value("Paracetamol"))
                .andExpect(jsonPath("$[0].dosageInstructions").value("Take 1 tablet every 8 hours"))
                .andExpect(jsonPath("$[0].doctorName").value("Dr. Smith"))
                .andExpect(jsonPath("$[0].patient").doesNotExist())
                .andExpect(jsonPath("$[0].doctor").doesNotExist());

        verify(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void getPrescriptions_forbiddenForPatientDoctorDoesNotTreat() throws Exception {
        doThrow(new AccessDeniedException("Not your patient"))
                .when(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");

        mockMvc.perform(get("/doctor/prescriptions/{patientId}", patientId))
                .andExpect(status().isForbidden());
    }
}
