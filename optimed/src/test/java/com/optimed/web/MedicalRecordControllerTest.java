package com.optimed.web;

import com.optimed.TestSecurityConfig;
import com.optimed.entity.MedicalRecord;
import com.optimed.entity.PatientProfile;
import com.optimed.service.AccessGuard;
import com.optimed.service.MedicalRecordService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MedicalRecordController.class)
@Import(TestSecurityConfig.class)
class MedicalRecordControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MedicalRecordService medicalRecordService;

    @MockitoBean
    private AccessGuard accessGuard;

    private MedicalRecord medicalRecord;
    private UUID patientId;
    private LocalDate recordDate;

    @BeforeEach
    void setUp() {
        patientId = UUID.randomUUID();
        recordDate = LocalDate.now();
        PatientProfile patient = PatientProfile.builder()
                .id(patientId)
                .fullName("John")
                .build();

        medicalRecord = MedicalRecord.builder()
                .id(UUID.randomUUID())
                .patient(patient)
                .diagnosis("Flu")
                .treatmentPlan("Rest and hydration")
                .recordDate(recordDate)
                .notes("Follow-up in one week")
                .build();
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void createMedicalRecord_savesValidRecord() throws Exception {
        mockMvc.perform(post("/doctor/medical-record")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("patientId", patientId.toString())
                        .param("diagnosis", "Flu")
                        .param("treatmentPlan", "Rest and hydration"))
                .andExpect(status().isOk())
                .andExpect(content().string("Medical record saved successfully!"));

        verify(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");
        verify(medicalRecordService).createMedicalRecord(any());
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void createMedicalRecord_rejectsMissingDiagnosis() throws Exception {
        mockMvc.perform(post("/doctor/medical-record")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("patientId", patientId.toString())
                        .param("treatmentPlan", "Rest and hydration"))
                .andExpect(status().isBadRequest());

        verify(medicalRecordService, never()).createMedicalRecord(any());
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void getMedicalRecords_returnsDtosWithoutPatient() throws Exception {
        when(medicalRecordService.getRecordsForPatient(patientId)).thenReturn(List.of(medicalRecord));

        mockMvc.perform(get("/doctor/medical-records/{patientId}", patientId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(1))
                .andExpect(jsonPath("$[0].diagnosis").value("Flu"))
                .andExpect(jsonPath("$[0].treatmentPlan").value("Rest and hydration"))
                .andExpect(jsonPath("$[0].recordDate").value(recordDate.toString()))
                .andExpect(jsonPath("$[0].notes").value("Follow-up in one week"))
                .andExpect(jsonPath("$[0].patient").doesNotExist());

        verify(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");
    }

    @Test
    @WithMockUser(username = "doctorUser", roles = {"DOCTOR"})
    void getMedicalRecords_forbiddenForPatientDoctorDoesNotTreat() throws Exception {
        doThrow(new AccessDeniedException("Not your patient"))
                .when(accessGuard).requireDoctorTreatsPatient(patientId, "doctorUser");

        mockMvc.perform(get("/doctor/medical-records/{patientId}", patientId))
                .andExpect(status().isForbidden());

        verify(medicalRecordService, never()).getRecordsForPatient(any());
    }
}
