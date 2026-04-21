package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CourseData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseDataRepository extends JpaRepository<CourseData, Integer> {

    List<CourseData> findByPartnerId(Integer partnerId);

    List<CourseData> findByPartnerIdAndIsActiveTrue(Integer partnerId);
    List<CourseData> findByPartnerIdInAndIsActiveTrue(List<Integer> partnerIds);

    Optional<CourseData> findByIdAndPartnerId(Integer id, Integer partnerId);

    @Query("""
            SELECT cd FROM CourseData cd
            LEFT JOIN FETCH cd.course
            WHERE cd.partnerId = :partnerId
            ORDER BY cd.createdAt DESC
            """)
    List<CourseData> findWithCourseByPartnerId(@Param("partnerId") Integer partnerId);
}
