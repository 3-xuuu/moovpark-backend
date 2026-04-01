package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Repository ClassSchedule — bao gồm query kiểm tra xung đột lịch.
 *
 * WHY JPQL thay vì Derived Method:
 *   Điều kiện "overlap" (startTime < s.endTime AND endTime > s.startTime) quá phức tạp
 *   để express bằng method name, phải dùng @Query tường minh.
 */
@Repository
public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Integer> {

    /**
     * Kiểm tra xung đột lịch — dịch từ IScheduleService.HasConflictAsync().
     *
     * LINQ gốc:
     *   ClassSchedules.AnyAsync(s =>
     *     s.Date == date.Date && s.Status == "Scheduled"
     *     && start < s.EndTime && end > s.StartTime
     *     && (s.TeacherId == teacherId || s.ClassId == classId))
     *
     * WHY dùng EXISTS thay vì COUNT: EXISTS dừng ngay khi tìm thấy 1 row → nhanh hơn.
     */
    @Query("""
            SELECT COUNT(s) > 0 FROM ClassSchedule s
            WHERE s.date = :date
              AND s.status = :status
              AND :startTime < s.endTime
              AND :endTime > s.startTime
              AND (s.teacherId = :teacherId OR s.classId = :classId)
            """)
    boolean existsConflict(
            @Param("teacherId") Integer teacherId,
            @Param("classId") Integer classId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("status") ScheduleStatus status
    );

    // LINQ: ClassSchedules.Where(s => s.PartnerId == partnerId).OrderBy(s => s.Date)
    List<ClassSchedule> findByPartnerIdOrderByDateAsc(Integer partnerId);

    // LINQ: ClassSchedules.Where(s => s.TeacherId == teacherId && s.Date == date)
    List<ClassSchedule> findByTeacherIdAndDate(Integer teacherId, LocalDate date);

    // LINQ: ClassSchedules.Where(s => s.ClassId == classId)
    List<ClassSchedule> findByClassId(Integer classId);

    List<ClassSchedule> findByTeacherIdAndDateBetween(Integer teacherId, LocalDate fromDate, LocalDate toDate);

    // LINQ: ClassSchedules.Where(s => s.PartnerId == partnerId && s.Date >= from && s.Date <= to)
    @Query("""
            SELECT s FROM ClassSchedule s
            WHERE s.partnerId = :partnerId
              AND s.date BETWEEN :fromDate AND :toDate
            ORDER BY s.date ASC, s.startTime ASC
            """)
    List<ClassSchedule> findByPartnerIdAndDateBetween(
            @Param("partnerId") Integer partnerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    // Load kèm scheduleLessons để tránh N+1 khi cần lesson list của buổi học
    @EntityGraph(attributePaths = {"scheduleLessons", "scheduleLessons.lesson"})
    List<ClassSchedule> findWithLessonsByClassId(Integer classId);

    @Query("SELECT cs FROM ClassSchedule cs " +
            "JOIN FETCH cs.classEntity " +
            "JOIN FETCH cs.teacher " +
            "LEFT JOIN FETCH cs.scheduleLessons " + // LEFT JOIN để lấy danh sách lessons
            "WHERE cs.teacherId = :teacherId AND cs.partnerId = :partnerId " +
            "AND cs.date >= :startOfWeek AND cs.date <= :endOfWeek")
    List<ClassSchedule> findByTeacherAndPartnerAndDateRange(
            @Param("teacherId") Integer teacherId, @Param("partnerId") Integer partnerId,
            @Param("startOfWeek") LocalDate startOfWeek, @Param("endOfWeek") LocalDate endOfWeek);

}
