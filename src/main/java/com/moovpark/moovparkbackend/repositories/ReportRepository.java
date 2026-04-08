package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReportRepository extends JpaRepository<Report, Integer> {

    List<Report> findByStudentId(Integer studentId);

    List<Report> findByTeacherId(Integer teacherId);

    List<Report> findByClassId(Integer classId);

    List<Report> findByPartnerId(Integer partnerId);

    List<Report> findByStudentIdAndPartnerId(Integer studentId, Integer partnerId);

    /**
     * WHY: Report list needs Student, Teacher, Class, Program names — single query prevents N+1.
     */
    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.partnerId = :partnerId
            ORDER BY r.createdAt DESC
            """)
    List<Report> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.id = :id
            """)
    Optional<Report> findWithDetailsById(@Param("id") Integer id);
}
