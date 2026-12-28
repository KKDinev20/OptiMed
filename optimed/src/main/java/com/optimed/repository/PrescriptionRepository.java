package com.optimed.repository;

import com.optimed.entity.Prescription;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PrescriptionRepository extends JpaRepository<Prescription, UUID> {
  List<Prescription> findByPatientId(UUID patientId);
}
