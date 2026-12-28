package com.optimed.repository;

import com.optimed.entity.DoctorProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DoctorRepository extends JpaRepository<DoctorProfile, UUID> {
  Optional<DoctorProfile> findByUserId(UUID userId);

  Optional<DoctorProfile> findByUserUsername(String username);
}
