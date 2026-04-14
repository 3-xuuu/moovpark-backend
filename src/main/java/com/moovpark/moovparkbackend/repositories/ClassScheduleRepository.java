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

@Repository
public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Integer> {

    @Query(value = """
            SELECT CASE WHEN COUNT(*) > 0 THEN 1 ELSE 0 END
            FROM class_schedules
            WHERE date = :date
              AND status = :status
              AND CAST(:startTime AS time) < end_time
              AND CAST(:endTime AS time) > start_time
              AND (teacher_id = :teacherId OR class_id = :classId)
            """, nativeQuery = true)
    int existsConflictCount(
            @Param("teacherId") Integer teacherId,
            @Param("classId") Integer classId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("status") String status
    );

    default boolean existsConflict(Integer teacherId, Integer classId, LocalDate date, 
                                  LocalTime startTime, LocalTime endTime, ScheduleStatus status) {
        return existsConflictCount(teacherId, classId, date, startTime, endTime, status.name()) > 0;
    }

        List<ClassSchedule> findByPartnerIdOrderByDateAsc(Integer partnerId);

        List<ClassSchedule> findByTeacherIdAndDate(Integer teacherId, LocalDate date);

        List<ClassSchedule> findByClassId(Integer classId);

        List<ClassSchedule> findByTeacherIdAndDateBetween(Integer teacherId, LocalDate fromDate, LocalDate toDate);

        @Query("""
                        SELECT s FROM ClassSchedule s
                        LEFT JOIN FETCH s.classEntity
                        LEFT JOIN FETCH s.teacher
                        WHERE s.partnerId = :partnerId
                          AND s.date BETWEEN :fromDate AND :toDate
                        ORDER BY s.date ASC, s.startTime ASC
                        """)
        List<ClassSchedule> findByPartnerIdAndDateBetween(
                        @Param("partnerId") Integer partnerId,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        @EntityGraph(attributePaths = { "lessons" })
        List<ClassSchedule> findWithLessonsByClassId(Integer classId);

        @Query("SELECT cs FROM ClassSchedule cs " +
                        "JOIN FETCH cs.classEntity " +
                        "JOIN FETCH cs.teacher " +
                        "LEFT JOIN FETCH cs.scheduleLessons " +
                        "WHERE cs.teacherId = :teacherId AND cs.partnerId = :partnerId " +
                        "AND cs.date >= :startOfWeek AND cs.date <= :endOfWeek")
        List<ClassSchedule> findByTeacherAndPartnerAndDateRange(
                        @Param("teacherId") Integer teacherId, @Param("partnerId") Integer partnerId,
                        @Param("startOfWeek") LocalDate startOfWeek, @Param("endOfWeek") LocalDate endOfWeek);

}
