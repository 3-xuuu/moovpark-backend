package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EnrollmentEventRepository extends JpaRepository<EnrollmentEvent, Integer> {

    /** Lịch sử một cặp (học viên, lớp), mới nhất trước. */
    List<EnrollmentEvent> findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(Integer studentId, Integer classId);
}
