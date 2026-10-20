package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.PayrollSessionConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Truy vấn buổi dạy đủ điều kiện trả lương (A10-01). "Đã kết thúc" = ngày trước hôm nay, hoặc hôm nay và đã quá giờ kết thúc. */
@Repository
public interface PayrollSessionConfirmationRepository extends JpaRepository<PayrollSessionConfirmation, Integer> {

    Optional<PayrollSessionConfirmation> findByClassScheduleId(Integer classScheduleId);

    /**
     * Buổi có check-in của chính giáo viên được xếp lịch và chưa bị xác nhận lại cho người khác: [teacherId, count].
     */
    @Query("""
            SELECT s.teacherId, COUNT(s) FROM ClassSchedule s
            WHERE s.teacherId IN :teacherIds
              AND s.date >= :from AND s.date <= :to
              AND (s.date < :today OR (s.date = :today AND s.endTime <= :nowTime))
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND s.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId IN :partnerIds)
              AND EXISTS (SELECT 1 FROM CheckIn ci WHERE ci.scheduleId = s.id AND ci.teacherId = s.teacherId)
              AND NOT EXISTS (SELECT 1 FROM PayrollSessionConfirmation pc WHERE pc.classScheduleId = s.id)
            GROUP BY s.teacherId
            """)
    List<Object[]> countCheckedInByTeacher(@Param("teacherIds") Collection<Integer> teacherIds,
                                           @Param("partnerIds") Collection<Integer> partnerIds,
                                           @Param("from") LocalDate from, @Param("to") LocalDate to,
                                           @Param("today") LocalDate today, @Param("nowTime") LocalTime nowTime);

    /** Như {@link #countCheckedInByTeacher} nhưng căn cứ là có điểm danh của buổi (payroll.sessionBasis = ATTENDANCE). */
    @Query("""
            SELECT s.teacherId, COUNT(s) FROM ClassSchedule s
            WHERE s.teacherId IN :teacherIds
              AND s.date >= :from AND s.date <= :to
              AND (s.date < :today OR (s.date = :today AND s.endTime <= :nowTime))
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND s.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId IN :partnerIds)
              AND EXISTS (SELECT 1 FROM Attendance a WHERE a.classScheduleId = s.id)
              AND NOT EXISTS (SELECT 1 FROM PayrollSessionConfirmation pc WHERE pc.classScheduleId = s.id)
            GROUP BY s.teacherId
            """)
    List<Object[]> countAttendedByTeacher(@Param("teacherIds") Collection<Integer> teacherIds,
                                          @Param("partnerIds") Collection<Integer> partnerIds,
                                          @Param("from") LocalDate from, @Param("to") LocalDate to,
                                          @Param("today") LocalDate today, @Param("nowTime") LocalTime nowTime);

    /** Buổi đã được học vụ xác nhận (đã kết thúc, chưa huỷ) theo người được trả: [paidTeacherId, count]. */
    @Query("""
            SELECT pc.paidTeacherId, COUNT(s) FROM ClassSchedule s, PayrollSessionConfirmation pc
            WHERE pc.classScheduleId = s.id
              AND pc.paidTeacherId IN :teacherIds
              AND s.date >= :from AND s.date <= :to
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND s.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId IN :partnerIds)
            GROUP BY pc.paidTeacherId
            """)
    List<Object[]> countConfirmedByPaidTeacher(@Param("teacherIds") Collection<Integer> teacherIds,
                                               @Param("partnerIds") Collection<Integer> partnerIds,
                                               @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * Danh sách "buổi chờ xác nhận": đã kết thúc, chưa huỷ, có giáo viên được xếp, chưa check-in và chưa được xác nhận.
     * Học vụ xem để xác nhận ngoại lệ (quên check-in, dạy thay).
     */
    @Query("""
            SELECT s FROM ClassSchedule s
            WHERE s.date >= :from AND s.date <= :to
              AND (s.date < :today OR (s.date = :today AND s.endTime <= :nowTime))
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND s.teacherId IS NOT NULL
              AND s.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId IN :partnerIds)
              AND NOT EXISTS (SELECT 1 FROM CheckIn ci WHERE ci.scheduleId = s.id AND ci.teacherId = s.teacherId)
              AND NOT EXISTS (SELECT 1 FROM PayrollSessionConfirmation pc WHERE pc.classScheduleId = s.id)
            ORDER BY s.date, s.startTime
            """)
    List<ClassSchedule> findPending(@Param("partnerIds") Collection<Integer> partnerIds,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to,
                                    @Param("today") LocalDate today, @Param("nowTime") LocalTime nowTime);
}
