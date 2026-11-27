package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TrialBooking;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrialBookingRepository extends JpaRepository<TrialBooking, Integer> {

    List<TrialBooking> findByLeadIdOrderByIdDesc(Integer leadId);

    List<TrialBooking> findByStudentIdOrderByIdDesc(Integer studentId);

    /** Danh sách học thử của trung tâm trong khoảng ngày buổi học; partnerId null = cả cây. Mới nhất trước. */
    @Query("""
            SELECT b FROM TrialBooking b, ClassSchedule s
            WHERE s.id = b.classScheduleId AND b.rootTenantId = :rootId
              AND (:partnerId IS NULL OR b.partnerId = :partnerId)
              AND s.date BETWEEN :from AND :to
            ORDER BY s.date DESC, s.startTime DESC, b.id DESC
            """)
    List<TrialBooking> findForTenant(@Param("rootId") Integer rootId, @Param("partnerId") Integer partnerId,
                                     @Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to,
                                     org.springframework.data.domain.Pageable page);

    /** Lượt học thử còn hiệu lực mà chưa nhắc, buổi trong khoảng ngày (AdmissionReminderJob lọc tiếp theo giờ trung tâm). */
    @Query("""
            SELECT b FROM TrialBooking b, ClassSchedule s
            WHERE s.id = b.classScheduleId AND b.status = com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.BOOKED
              AND b.reminderSentAt IS NULL AND s.date BETWEEN :from AND :to
            """)
    List<TrialBooking> findRemindable(@Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to);

    List<TrialBooking> findByClassScheduleIdOrderByIdAsc(Integer classScheduleId);

    @Query("SELECT b FROM TrialBooking b WHERE b.id = :id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TrialBooking> findByIdForUpdate(@Param("id") Integer id);

    /** Số lead (trong danh sách) đã đặt học thử, không tính lượt đã huỷ. KPI phễu tuyển sinh. */
    @Query("""
            SELECT COUNT(DISTINCT b.leadId) FROM TrialBooking b
            WHERE b.leadId IN :leadIds AND b.status <> com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.CANCELLED
            """)
    long countLeadsWithTrial(@Param("leadIds") java.util.Collection<Integer> leadIds);

    /** Số lead (trong danh sách) thật sự đã đến học thử (có mặt, hoặc ở lại học sau buổi thử). */
    @Query("""
            SELECT COUNT(DISTINCT b.leadId) FROM TrialBooking b
            WHERE b.leadId IN :leadIds
              AND b.status IN (com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.ATTENDED,
                               com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.CONVERTED)
            """)
    long countLeadsAttendedTrial(@Param("leadIds") java.util.Collection<Integer> leadIds);

    /** Số chỗ buổi này đang bị học thử chiếm. */
    @Query("""
            SELECT COUNT(b) FROM TrialBooking b
            WHERE b.classScheduleId = :scheduleId
              AND b.status IN (com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.BOOKED,
                               com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.ATTENDED,
                               com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.CONVERTED)
            """)
    long countHeldBySchedule(@Param("scheduleId") Integer scheduleId);

    /** Lượt học thử của lead chưa bị huỷ / vắng (tính vào hạn mức mỗi lead). */
    @Query("""
            SELECT COUNT(b) FROM TrialBooking b
            WHERE b.leadId = :leadId
              AND b.status IN (com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.BOOKED,
                               com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.ATTENDED,
                               com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.CONVERTED)
            """)
    long countUsedByLead(@Param("leadId") Integer leadId);

    boolean existsByLeadIdAndClassScheduleIdAndStatusIn(Integer leadId, Integer classScheduleId,
            java.util.Collection<com.moovpark.moovparkbackend.models.enums.TrialBookingStatus> statuses);
}
