package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AttendanceCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AttendanceCorrectionRepository extends JpaRepository<AttendanceCorrection, Integer> {

    List<AttendanceCorrection> findByClassScheduleIdAndStudentIdOrderByIdDesc(Integer classScheduleId, Integer studentId);
}
