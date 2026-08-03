package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobInterview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobInterviewRepository extends JpaRepository<JobInterview, Integer> {

    List<JobInterview> findByJobApplicationIdOrderByScheduledAtDesc(Integer jobApplicationId);

    List<JobInterview> findByJobApplicationIdInOrderByScheduledAtDesc(List<Integer> jobApplicationIds);
}
