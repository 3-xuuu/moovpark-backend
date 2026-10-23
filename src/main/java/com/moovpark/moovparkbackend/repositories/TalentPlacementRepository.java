package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentPlacement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TalentPlacementRepository extends JpaRepository<TalentPlacement, Integer> {

    Optional<TalentPlacement> findByClassIdAndTeacherIdAndEndedAtIsNull(Integer classId, Integer teacherId);

    List<TalentPlacement> findByRootPartnerIdAndEndedAtIsNull(Integer rootPartnerId);

    /** Báo cáo admin: [rootPartnerId, số gia sư Talent còn trong thời hạn tính phí tại ngày {@code date}]. */
    @Query("""
            SELECT p.rootPartnerId, COUNT(DISTINCT p.teacherId) FROM TalentPlacement p
            WHERE p.validFrom <= :date AND (p.validTo IS NULL OR p.validTo >= :date)
            GROUP BY p.rootPartnerId
            """)
    List<Object[]> countTutorsInFeePeriod(@Param("date") LocalDate date);

    /** Mọi placement của trung tâm gốc, mới nhất trước — màn "gia sư Talent đang giao lớp". */
    List<TalentPlacement> findByRootPartnerIdOrderByIdDesc(Integer rootPartnerId);

    /**
     * Placement còn trong thời hạn tính phí (hoặc vừa hết, còn buổi chưa quét): đầu vào của job tính phí. Kết thúc hợp tác không loại
     * placement ra — phí đi theo gia sư, gia sư còn dạy ở trung tâm thì còn bị tính. Mới nhất trước: gia sư được tuyển lại thì
     * mức lương mới nhất làm căn cứ.
     */
    @Query("SELECT p FROM TalentPlacement p WHERE p.validTo IS NULL OR p.validTo >= :cutoff ORDER BY p.id DESC")
    List<TalentPlacement> findSweepable(@Param("cutoff") LocalDate cutoff);

    /** Placement đang bao một buổi của lớp tại ngày học (huỷ buổi → tìm phí cần đảo). */
    @Query("""
            SELECT p FROM TalentPlacement p
            WHERE p.classId = :classId AND p.teacherId = :teacherId
              AND p.validFrom <= :date AND (p.validTo IS NULL OR p.validTo >= :date)
            ORDER BY p.id DESC
            """)
    List<TalentPlacement> findCovering(@Param("classId") Integer classId, @Param("teacherId") Integer teacherId,
                                       @Param("date") LocalDate date);

    /**
     * Buổi gia sư Talent đã dạy xong mà chưa có dòng phí, ở BẤT KỲ lớp nào của trung tâm gốc (trụ sở hoặc chi nhánh): đã kết
     * thúc (theo giờ trung tâm), chưa huỷ. Không lọc theo lớp được giao: trung tâm không né phí được bằng cách Hired không chọn
     * lớp rồi tự xếp lớp, hay kết thúc hợp tác rồi xếp lớp khác. "Đã dạy" CÙNG định nghĩa với lương
     * ({@code PayrollSessionConfirmationRepository}): theo {@code payroll.sessionBasis} có check-in của đúng giáo viên được xếp lịch /
     * có điểm danh / không cần gì (SCHEDULE); buổi được học vụ xác nhận thì chỉ tính cho {@code paidTeacherId}. Nhờ vậy phí và
     * lương không lệch nhau và trung tâm không né phí bằng cách không cho gia sư check-in.
     */
    @Query("""
            SELECT s.id FROM ClassSchedule s
            WHERE s.classId IN (SELECT c.id FROM ClassEntity c
                                WHERE c.partnerId = :rootId
                                   OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
              AND s.date >= :from AND s.date <= :to
              AND (s.date < :today OR (s.date = :today AND s.endTime <= :nowTime))
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND (
                    (NOT EXISTS (SELECT 1 FROM PayrollSessionConfirmation pc WHERE pc.classScheduleId = s.id)
                     AND s.teacherId = :teacherId
                     AND (:basis = 'SCHEDULE'
                          OR (:basis = 'CHECK_IN' AND EXISTS (
                                SELECT 1 FROM CheckIn ci WHERE ci.scheduleId = s.id AND ci.teacherId = s.teacherId))
                          OR (:basis = 'ATTENDANCE' AND EXISTS (
                                SELECT 1 FROM Attendance a WHERE a.classScheduleId = s.id))))
                 OR EXISTS (SELECT 1 FROM PayrollSessionConfirmation pc2
                            WHERE pc2.classScheduleId = s.id AND pc2.paidTeacherId = :teacherId)
              )
              AND NOT EXISTS (SELECT 1 FROM TalentWalletLedgerEntry l
                              WHERE l.scheduleId = s.id
                                AND l.entryType = com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType.FEE)
            ORDER BY s.date, s.id
            """)
    List<Integer> findUnchargedTaughtScheduleIds(@Param("rootId") Integer rootId, @Param("teacherId") Integer teacherId,
                                                 @Param("basis") String basis, @Param("from") LocalDate from, @Param("to") LocalDate to,
                                                 @Param("today") LocalDate today, @Param("nowTime") LocalTime nowTime);
}
