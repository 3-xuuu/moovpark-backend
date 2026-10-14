package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MakeupRight;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MakeupRightRepository extends JpaRepository<MakeupRight, Integer> {

    boolean existsByStudentIdAndSourceScheduleId(Integer studentId, Integer sourceScheduleId);

    List<MakeupRight> findByStudentIdOrderByExpiresOnAscIdAsc(Integer studentId);

    /** Số quyền đã cấp cho (học viên, lớp gốc), không tính quyền bị huỷ. */
    @Query("""
            SELECT COUNT(m) FROM MakeupRight m
            WHERE m.studentId = :studentId AND m.homeClassId = :classId
              AND m.status <> com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.CANCELLED
              AND m.source = com.moovpark.moovparkbackend.models.enums.MakeupRightSource.EXCUSED_ABSENCE
            """)
    long countExcusedGrants(@Param("studentId") Integer studentId, @Param("classId") Integer classId);

    /** Quyền đã đặt vào buổi này của học viên này (đang chờ đến hoặc đã đi). */
    @Query("""
            SELECT m FROM MakeupRight m
            WHERE m.studentId = :studentId AND m.bookedScheduleId = :scheduleId
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.BOOKED,
                               com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.USED)
            """)
    Optional<MakeupRight> findBooking(@Param("studentId") Integer studentId, @Param("scheduleId") Integer scheduleId);

    /** Số học viên học bù đã đặt vào buổi này (tính vào sĩ số buổi). */
    @Query("""
            SELECT COUNT(m) FROM MakeupRight m
            WHERE m.bookedScheduleId = :scheduleId
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.BOOKED,
                               com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.USED)
            """)
    long countBookedForSchedule(@Param("scheduleId") Integer scheduleId);

    @Query("""
            SELECT m FROM MakeupRight m
            WHERE m.bookedScheduleId = :scheduleId
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.BOOKED,
                               com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.USED)
            ORDER BY m.id
            """)
    List<MakeupRight> findBookedForSchedule(@Param("scheduleId") Integer scheduleId);

    @Query("SELECT m FROM MakeupRight m WHERE m.id = :id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MakeupRight> findByIdForUpdate(@Param("id") Integer id);

    @Query("""
            SELECT m FROM MakeupRight m
            WHERE m.studentId = :studentId AND m.homeClassId = :classId
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.AVAILABLE,
                               com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.BOOKED)
            """)
    List<MakeupRight> findLiveByEnrollment(@Param("studentId") Integer studentId, @Param("classId") Integer classId);

    /** Quyền còn sống mà quá hạn dùng — job hằng ngày. */
    @Query("""
            SELECT m.id FROM MakeupRight m
            WHERE m.expiresOn < :today
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.AVAILABLE,
                               com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.BOOKED)
            ORDER BY m.expiresOn ASC
            """)
    List<Integer> findExpiredIds(@Param("today") LocalDate today);

    @Query("""
            SELECT m.id FROM MakeupRight m
            WHERE m.expiryRemindedAt IS NULL AND m.expiresOn BETWEEN :today AND :until
              AND m.status = com.moovpark.moovparkbackend.models.enums.MakeupRightStatus.AVAILABLE
            ORDER BY m.expiresOn ASC
            """)
    List<Integer> findIdsNeedingExpiryReminder(@Param("today") LocalDate today, @Param("until") LocalDate until);
}
