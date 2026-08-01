package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostSummary;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface JobPostService {

    // ──── Partner admin (center/complex quản tin của mình) ────

    JobPostSummary createJobPost(CreateJobPostRequest request, Integer partnerId);

    JobPostDetail updateJobPost(Integer id, UpdateJobPostRequest request, Integer partnerId);

    void publishJobPost(Integer id, Integer partnerId);

    void closeJobPost(Integer id, Integer partnerId);

    Page<JobPostSummary> listJobPosts(Integer partnerId, Pageable pageable);

    JobPostDetail getJobPost(Integer id, Integer partnerId);

    // ──── Public (talent.moovpark.com) ────

    Page<PublicJobSummary> searchPublicJobs(
            String country, String province, JobRoleKind roleKind,
            EmploymentType employmentType, String keyword, Pageable pageable);

    PublicJobDetail getPublicJobBySlug(String slug);
}
