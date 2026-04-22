package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Attendance;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Integer> {

    // Lấy điểm danh của một buổi học
    List<Attendance> findByClassScheduleId(Integer classScheduleId);

    // Lấy điểm danh của một học sinh
    List<Attendance> findByStudentId(Integer studentId);

    // Kiểm tra học sinh đã được điểm danh chưa trong buổi học
    boolean existsByClassScheduleIdAndStudentId(Integer classScheduleId, Integer studentId);

    Optional<Attendance> findByClassScheduleIdAndStudentId(Integer classScheduleId, Integer studentId);

    // LINQ: Attendances.Where(a => a.ClassScheduleId == scheduleId).Include(a => a.Student).Include(a => a.LeaveRequest)
    @EntityGraph(attributePaths = {"student", "leaveRequest"})
    List<Attendance> findWithDetailsByClassScheduleId(Integer classScheduleId);

    /** [APP - Teacher] Batch lấy attendance của nhiều schedule để tránh N+1. */
    @EntityGraph(attributePaths = {"student", "leaveRequest"})
    List<Attendance> findWithDetailsByClassScheduleIdIn(List<Integer> classScheduleIds);

    // Thống kê điểm danh theo trạng thái
    @Query("""
            SELECT a.status, COUNT(a) FROM Attendance a
            WHERE a.studentId = :studentId
            GROUP BY a.status
            """)
    List<Object[]> countByStudentIdGroupByStatus(@Param("studentId") Integer studentId);
}
