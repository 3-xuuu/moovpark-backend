package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface JobPostRepository extends JpaRepository<JobPost, Integer> {

    Optional<JobPost> findByIdAndPartnerId(Integer id, Integer partnerId);

    Page<JobPost> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId, Pageable pageable);

    /** Quota usage — v1: partnerId trong JobPost LUÔN là root (chưa mở delegation). */
    long countByPartnerId(Integer partnerId);

    boolean existsBySlug(String slug);

    Optional<JobPost> findBySlugAndStatus(String slug, JobPostStatus status);

    @Query("""
            SELECT jp FROM JobPost jp
            WHERE jp.status = :status
              AND (jp.expiresAt IS NULL OR jp.expiresAt > :now)
              AND (:country IS NULL OR jp.country = :country)
              AND (:province IS NULL OR jp.province = :province)
              AND (:roleKind IS NULL OR jp.roleKind = :roleKind)
              AND (:employmentType IS NULL OR jp.employmentType = :employmentType)
              AND (:keyword IS NULL OR LOWER(jp.title) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY jp.publishedAt DESC
            """)
    Page<JobPost> searchPublic(
            @Param("status") JobPostStatus status,
            @Param("now") LocalDateTime now,
            @Param("country") String country,
            @Param("province") String province,
            @Param("roleKind") com.moovpark.moovparkbackend.models.enums.JobRoleKind roleKind,
            @Param("employmentType") com.moovpark.moovparkbackend.models.enums.EmploymentType employmentType,
            @Param("keyword") String keyword,
            Pageable pageable);
}
