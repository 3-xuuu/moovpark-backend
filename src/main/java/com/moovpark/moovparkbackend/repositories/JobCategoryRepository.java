package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobCategoryRepository extends JpaRepository<JobCategory, Integer> {

    List<JobCategory> findByIsActiveTrueOrderByGroupCodeAscSortOrderAsc();

    List<JobCategory> findAllByOrderByGroupCodeAscSortOrderAsc();

    Optional<JobCategory> findByCode(String code);

    Optional<JobCategory> findBySlug(String slug);

    boolean existsByCode(String code);

    boolean existsBySlug(String slug);
}
