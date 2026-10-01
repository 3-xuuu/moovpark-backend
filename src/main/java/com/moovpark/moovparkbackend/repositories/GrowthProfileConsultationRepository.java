package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.GrowthProfileConsultation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GrowthProfileConsultationRepository extends JpaRepository<GrowthProfileConsultation, Integer> {
    List<GrowthProfileConsultation> findByProfileIdAndParentId(Integer profileId, Integer parentId);

    Optional<GrowthProfileConsultation> findByProfileIdAndParentIdAndCourseId(
            Integer profileId, Integer parentId, Integer courseId);
}
