package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassEndReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClassEndReviewRepository extends JpaRepository<ClassEndReview, Integer> {
    Optional<ClassEndReview> findByClassId(Integer classId);

    List<ClassEndReview> findByRootTenantIdAndStatusOrderByOpenedAtAsc(Integer rootTenantId, String status);
}
