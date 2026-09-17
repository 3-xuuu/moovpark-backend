package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AssignmentRepository extends JpaRepository<Assignment, Integer> {

    List<Assignment> findByClassScheduleId(Integer classScheduleId);

    List<Assignment> findByTeacherId(Integer teacherId);

    @Query("""
            SELECT a FROM Assignment a
            JOIN FETCH a.teacher
            JOIN FETCH a.classSchedule cs
            WHERE cs.partnerId = :partnerId
            ORDER BY a.assignedAt DESC
            """)
    List<Assignment> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    /**
     * [APP] Lấy assignment theo list classScheduleIds (dùng cho mobile Parent
     * để fetch tất cả bài tập của tuần hiện tại sau khi đã có danh sách schedule).
     *
     * <p>WHY JOIN FETCH teacher + classSchedule: tránh N+1 khi map sang DTO
     * cần teacherName + className.</p>
     */
    @Query("""
            SELECT a FROM Assignment a
            JOIN FETCH a.teacher
            JOIN FETCH a.classSchedule cs
            LEFT JOIN FETCH cs.classEntity
            WHERE a.classScheduleId IN :scheduleIds
            ORDER BY a.assignedAt DESC
            """)
    List<Assignment> findWithDetailsByClassScheduleIdIn(@Param("scheduleIds") List<Integer> scheduleIds);

    /**
     * Assignment giao trong 1 LỚP, trong khoảng ngày buổi học — cho nháp AI (plan AI_SERVICE §7)
     * gom bài tập về nhà đúng lớp/kỳ đang chấm, không lẫn lớp khác của cùng HS.
     */
    @Query("""
            SELECT a FROM Assignment a
            JOIN a.classSchedule cs
            WHERE cs.classId = :classId
              AND cs.date >= :from
              AND cs.date <= :to
            ORDER BY a.assignedAt ASC
            """)
    List<Assignment> findByClassIdAndDateRange(
            @Param("classId") Integer classId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /**
     * [APP - Teacher] Lấy assignment do 1 teacher tạo, kèm detail để tránh N+1.
     */
    @Query("""
            SELECT a FROM Assignment a
            JOIN FETCH a.teacher
            JOIN FETCH a.classSchedule cs
            LEFT JOIN FETCH cs.classEntity
            WHERE a.teacherId = :teacherId
            ORDER BY a.assignedAt DESC
            """)
    List<Assignment> findWithDetailsByTeacherId(@Param("teacherId") Integer teacherId);
}
