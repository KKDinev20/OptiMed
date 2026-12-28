package com.optimed.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.optimed.dto.DoctorRequest;
import com.optimed.dto.EditDoctorRequest;
import com.optimed.entity.DoctorProfile;
import com.optimed.entity.TimeSlot;
import com.optimed.entity.User;
import com.optimed.entity.enums.Gender;
import com.optimed.entity.enums.Specialization;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DoctorMapperTest {

  private DoctorProfile doctor;
  private List<TimeSlot> slots;

  @BeforeEach
  void setUp() {
    slots =
        List.of(
            TimeSlot.builder().startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(12, 0)).build());

    doctor =
        DoctorProfile.builder()
            .id(UUID.randomUUID())
            .user(User.builder().email("account@example.com").build())
            .email("profile@example.com")
            .fullName("Dr. John Doe")
            .specialization(Specialization.CARDIOLOGY)
            .experienceYears(10)
            .gender(Gender.MALE)
            .bio("Experienced cardiologist")
            .availableDays(Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
            .availableTimeSlots(slots)
            .contactInfo("123456789")
            .avatarUrl("/uploads/avatar.jpg")
            .build();
  }

  @Test
  void mapToEditDoctorRequest_copiesEveryEditableField() {
    EditDoctorRequest settings = DoctorMapper.mapToEditDoctorRequest(doctor);

    assertThat(settings.getFullName()).isEqualTo("Dr. John Doe");
    assertThat(settings.getSpecialization()).isEqualTo(Specialization.CARDIOLOGY);
    assertThat(settings.getExperienceYears()).isEqualTo(10);
    assertThat(settings.getBio()).isEqualTo("Experienced cardiologist");
    assertThat(settings.getAvailableDays())
        .containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.THURSDAY);
    assertThat(settings.getAvailableTimeSlots()).isEqualTo(slots);
    assertThat(settings.getContactInfo()).isEqualTo("123456789");
    assertThat(settings.getAvatarUrl()).isEqualTo("/uploads/avatar.jpg");
  }

  @Test
  void mapToEditDoctorRequest_usesTheAccountEmailNotTheProfileEmail() {
    assertThat(DoctorMapper.mapToEditDoctorRequest(doctor).getEmail())
        .isEqualTo("account@example.com");
  }

  @Test
  void mapToEditDoctorRequest_leavesAvatarNullWhenDoctorHasNone() {
    doctor.setAvatarUrl(null);

    assertThat(DoctorMapper.mapToEditDoctorRequest(doctor).getAvatarUrl()).isNull();
  }

  @Test
  void mapToDoctorRequest_copiesPublicProfileFields() {
    DoctorRequest dto = DoctorMapper.mapToDoctorRequest(doctor);

    assertThat(dto.getId()).isEqualTo(doctor.getId());
    assertThat(dto.getFullName()).isEqualTo("Dr. John Doe");
    assertThat(dto.getSpecialization()).isEqualTo(Specialization.CARDIOLOGY);
    assertThat(dto.getExperienceYears()).isEqualTo(10);
    assertThat(dto.getGender()).isEqualTo(Gender.MALE);
    assertThat(dto.getBio()).isEqualTo("Experienced cardiologist");
    assertThat(dto.getAvailableDays())
        .containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.THURSDAY);
    assertThat(dto.getAvailableTimeSlots()).isEqualTo(slots);
    assertThat(dto.getContactInfo()).isEqualTo("123456789");
    assertThat(dto.getAvatarUrl()).isEqualTo("/uploads/avatar.jpg");
  }

  @Test
  void mapToDoctorRequest_usesTheProfileEmail() {
    assertThat(DoctorMapper.mapToDoctorRequest(doctor).getEmail()).isEqualTo("profile@example.com");
  }

  @Test
  void mapToDoctorRequest_neverIncludesAnUploadedFile() {
    assertThat(DoctorMapper.mapToDoctorRequest(doctor).getAvatarFile()).isNull();
  }
}
