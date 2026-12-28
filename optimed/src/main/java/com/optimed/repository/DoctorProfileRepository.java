package com.optimed.repository;

import com.optimed.entity.DoctorProfile;
import com.optimed.entity.enums.Specialization;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, UUID> {

  List<DoctorProfile> findBySpecialization(Specialization specialization);

  @Query("SELECT d FROM DoctorProfile d WHERE SIZE(d.reviews) >= :minReviews")
  List<DoctorProfile> findByReviewsGreaterThanEqual(@Param("minReviews") Integer minReviews);

  @Query(
      "SELECT d FROM DoctorProfile d WHERE d.specialization = :specialization AND SIZE(d.reviews) >= :minReviews")
  List<DoctorProfile> findBySpecializationAndReviewsGreaterThanEqual(
      @Param("specialization") Specialization specialization,
      @Param("minReviews") Integer minReviews);
}
