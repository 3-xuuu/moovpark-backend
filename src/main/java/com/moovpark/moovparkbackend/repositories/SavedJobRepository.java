package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SavedJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedJobRepository extends JpaRepository<SavedJob, Integer> {

    List<SavedJob> findByTalentProfileIdOrderByCreatedAtDesc(Integer talentProfileId);

    Optional<SavedJob> findByTalentProfileIdAndJobPostId(Integer talentProfileId, Integer jobPostId);

    /** Đánh dấu tin nào đang được lưu khi đổ danh sách — tránh N+1. */
    List<SavedJob> findByTalentProfileIdAndJobPostIdIn(Integer talentProfileId, List<Integer> jobPostIds);
}
