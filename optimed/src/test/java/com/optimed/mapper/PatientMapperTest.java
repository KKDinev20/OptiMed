package com.optimed.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.optimed.dto.EditPatientRequest;
import com.optimed.entity.PatientProfile;
import com.optimed.entity.User;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PatientMapperTest {

  private PatientProfile patient;

  @BeforeEach
  void setUp() {
    patient =
        PatientProfile.builder()
            .user(User.builder().email("patient@example.com").build())
            .fullName("Jane Doe")
            .address("123 Main St, City, Country")
            .phoneNumber("987654321")
            .dateOfBirth(LocalDate.of(1995, 4, 12))
            .medicalHistory("No significant medical history")
            .avatarUrl("/uploads/patient.jpg")
            .build();
  }

  @Test
  void mapToEditPatient_copiesEveryEditableField() {
    EditPatientRequest settings = PatientMapper.mapToEditPatient(patient);

    assertThat(settings.getFullName()).isEqualTo("Jane Doe");
    assertThat(settings.getAddress()).isEqualTo("123 Main St, City, Country");
    assertThat(settings.getPhoneNumber()).isEqualTo("987654321");
    assertThat(settings.getDateOfBirth()).isEqualTo(LocalDate.of(1995, 4, 12));
    assertThat(settings.getMedicalHistory()).isEqualTo("No significant medical history");
    assertThat(settings.getAvatarUrl()).isEqualTo("/uploads/patient.jpg");
  }

  @Test
  void mapToEditPatient_usesTheAccountEmail() {
    assertThat(PatientMapper.mapToEditPatient(patient).getEmail()).isEqualTo("patient@example.com");
  }

  @Test
  void mapToEditPatient_keepsMissingOptionalFieldsNull() {
    PatientProfile bare =
        PatientProfile.builder()
            .user(User.builder().email("new@example.com").build())
            .fullName("New Patient")
            .build();

    EditPatientRequest settings = PatientMapper.mapToEditPatient(bare);

    assertThat(settings.getFullName()).isEqualTo("New Patient");
    assertThat(settings.getAddress()).isNull();
    assertThat(settings.getDateOfBirth()).isNull();
    assertThat(settings.getAvatarUrl()).isNull();
  }
}
