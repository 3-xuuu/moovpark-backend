package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Integer> {

    List<AssignmentSubmission> findByAssignmentId(Integer assignmentId);

    Optional<AssignmentSubmission> findByAssignmentIdAndStudentId(Integer assignmentId, Integer studentId);

    @EntityGraph(attributePaths = {"attachments", "student"})
    List<AssignmentSubmission> findWithDetailsByAssignmentId(Integer assignmentId);
}
