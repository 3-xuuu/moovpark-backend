package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyLessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademyLessonProgressRepository extends JpaRepository<AcademyLessonProgress, Integer> {

    List<AcademyLessonProgress> findByEnrollmentId(Integer enrollmentId);

    Optional<AcademyLessonProgress> findByEnrollmentIdAndLessonId(Integer enrollmentId, Integer lessonId);

    /** Số bài ĐÃ hoàn thành của 1 lượt ghi danh — tử số khi tính progressPct. */
    @Query("""
            SELECT COUNT(p) FROM AcademyLessonProgress p
            WHERE p.enrollmentId = :enrollmentId AND p.completedAt IS NOT NULL
            """)
    long countCompleted(@Param("enrollmentId") Integer enrollmentId);
}
