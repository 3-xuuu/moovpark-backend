package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssignmentRepository extends JpaRepository<Assignment, Integer> {

    List<Assignment> findByClassScheduleId(Integer classScheduleId);

    List<Assignment> findByTeacherId(Integer teacherId);

    /**
     * WHY: List assignments scoped to partner via ClassSchedule → partnerId.
     * JOIN FETCH teacher + classSchedule to prevent N+1.
     */
    @Query("""
            SELECT a FROM Assignment a
            JOIN FETCH a.teacher
            JOIN FETCH a.classSchedule cs
            WHERE cs.partnerId = :partnerId
            ORDER BY a.assignedAt DESC
            """)
    List<Assignment> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);
}
