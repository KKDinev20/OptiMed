package com.optimed.repository;

import com.optimed.entity.MedicalRecord;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, UUID> {
  List<MedicalRecord> findByPatientId(UUID patientId);
}
