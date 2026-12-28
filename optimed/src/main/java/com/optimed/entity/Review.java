package com.optimed.entity;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Review {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "doctor_id", nullable = false)
  private DoctorProfile doctor;

  @ManyToOne
  @JoinColumn(name = "patient_id", nullable = false)
  private PatientProfile patient;

  @Column(nullable = false)
  private int rating;

  @Column(length = 1000, nullable = true)
  private String comment;
}
