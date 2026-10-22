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

    /** Mọi placement của trung tâm gốc, mới nhất trước — màn "gia sư Talent đang giao lớp". */
    List<TalentPlacement> findByRootPartnerIdOrderByIdDesc(Integer rootPartnerId);

    /** Placement còn hiệu lực hoặc vừa kết thúc gần đây (còn buổi chưa quét phí): đầu vào của job tính phí. */
    @Query("SELECT p FROM TalentPlacement p WHERE p.endedAt IS NULL OR p.endedAt >= :cutoff ORDER BY p.id")
    List<TalentPlacement> findSweepable(@Param("cutoff") LocalDateTime cutoff);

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
     * Buổi của placement đã dạy xong mà chưa có dòng phí: đã kết thúc (theo giờ trung tâm), chưa huỷ, do đúng gia sư của placement dạy
     * và gia sư đã check-in chính buổi đó. Chặt hơn cố ý: không có check-in thì trung tâm không thể né phí bằng cách bỏ qua điểm
     * danh, và không tính nhầm buổi gia sư vắng. (Khi có xác nhận buổi thủ công của học vụ, định nghĩa này sẽ nới theo lương.)
     */
    @Query("""
            SELECT s.id FROM ClassSchedule s
            WHERE s.classId = :classId
              AND s.teacherId = :teacherId
              AND s.date >= :from AND s.date <= :to
              AND (s.date < :today OR (s.date = :today AND s.endTime <= :nowTime))
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND EXISTS (SELECT 1 FROM CheckIn ci WHERE ci.scheduleId = s.id AND ci.teacherId = s.teacherId)
              AND NOT EXISTS (SELECT 1 FROM TalentWalletLedgerEntry l
                              WHERE l.scheduleId = s.id
                                AND l.entryType = com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType.FEE)
            ORDER BY s.date, s.id
            """)
    List<Integer> findUnchargedTaughtScheduleIds(@Param("classId") Integer classId, @Param("teacherId") Integer teacherId,
                                                 @Param("from") LocalDate from, @Param("to") LocalDate to,
                                                 @Param("today") LocalDate today, @Param("nowTime") LocalTime nowTime);
}
