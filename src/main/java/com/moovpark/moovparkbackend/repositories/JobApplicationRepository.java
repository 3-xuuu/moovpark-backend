package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Integer> {

    boolean existsByJobPostIdAndTalentProfileId(Integer jobPostId, Integer talentProfileId);

    Page<JobApplication> findByJobPostIdOrderByCreatedAtDesc(Integer jobPostId, Pageable pageable);

    List<JobApplication> findByTalentProfileIdOrderByCreatedAtDesc(Integer talentProfileId);

    Optional<JobApplication> findByIdAndJobPostId(Integer id, Integer jobPostId);

    long countByJobPostId(Integer jobPostId);
}
