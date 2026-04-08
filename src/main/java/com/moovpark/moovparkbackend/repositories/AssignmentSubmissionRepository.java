package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Integer> {

    List<AssignmentSubmission> findByAssignmentId(Integer assignmentId);

    Optional<AssignmentSubmission> findByAssignmentIdAndStudentId(Integer assignmentId, Integer studentId);

    @Query("""
            SELECT s FROM AssignmentSubmission s
            JOIN FETCH s.student
            LEFT JOIN FETCH s.parent
            WHERE s.assignmentId = :assignmentId
            ORDER BY s.submittedAt DESC
            """)
    List<AssignmentSubmission> findWithDetailsByAssignmentId(@Param("assignmentId") Integer assignmentId);
}
