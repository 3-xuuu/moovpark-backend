package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Assignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssignmentRepository extends JpaRepository<Assignment, Integer> {

    List<Assignment> findByClassScheduleId(Integer classScheduleId);

    List<Assignment> findByTeacherId(Integer teacherId);

    // Load kèm attachments để tránh N+1
    @EntityGraph(attributePaths = {"attachments"})
    Optional<Assignment> findWithAttachmentsById(Integer id);
}
