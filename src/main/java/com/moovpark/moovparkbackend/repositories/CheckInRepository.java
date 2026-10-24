package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CheckIn;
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
public interface CheckInRepository extends JpaRepository<CheckIn, Integer> {

    Optional<CheckIn> findByScheduleId(Integer scheduleId);

    List<CheckIn> findByTeacherId(Integer teacherId);

    boolean existsByScheduleId(Integer scheduleId);

    /**
     * Projection cho báo cáo check-in giáo viên: 1 dòng / lần check-in.
     *
     * <p>WHY trả về dòng thô thay vì AVG ngay trong SQL: tính "muộn bao nhiêu
     * phút" cần trừ {@code checkInTime} cho ({@code date} + {@code startTime}),
     * mà JPQL không có phép cộng DATE với TIME chạy được trên mọi dialect. Số
     * dòng ở đây = số lần check-in trong khoảng ngày (nhỏ), nên gom lại trong
     * Java vẫn rẻ hơn nhiều so với gọi {@code existsByScheduleId} từng buổi như
     * code cũ.</p>
     */
    /** Một lần check-in kèm bối cảnh buổi học, cho màn trung tâm xem từng lần check-in (ảnh, giờ). */
    interface CheckInDetailRow {
        Integer getId();
        Integer getScheduleId();
        Integer getTeacherId();
        Integer getClassId();
        LocalDateTime getCheckInTime();
        LocalDateTime getCheckOutTime();
        String getPhotoUrl();
        String getCheckOutPhotoUrl();
        LocalDate getSessionDate();
        LocalTime getStartTime();
    }

    /** Check-in trong khoảng ngày của các lớp thuộc {@code partnerIds}, mới nhất trước. */
    @Query("""
            SELECT c.id AS id, c.scheduleId AS scheduleId, c.teacherId AS teacherId, s.classId AS classId,
                   c.checkInTime AS checkInTime, c.checkOutTime AS checkOutTime, c.photoUrl AS photoUrl, c.checkOutPhotoUrl AS checkOutPhotoUrl, s.date AS sessionDate, s.startTime AS startTime
            FROM CheckIn c
            JOIN c.schedule s
            WHERE s.date >= :from AND s.date <= :to
              AND s.classId IN (SELECT cl.id FROM ClassEntity cl WHERE cl.partnerId IN :partnerIds)
            ORDER BY s.date DESC, s.startTime DESC, c.id DESC
            """)
    List<CheckInDetailRow> findDetailsInRange(@Param("partnerIds") java.util.Collection<Integer> partnerIds,
                                              @Param("from") LocalDate from, @Param("to") LocalDate to,
                                              org.springframework.data.domain.Pageable page);

    interface TeacherCheckInRow {
        Integer getTeacherId();
        Integer getScheduleId();
        LocalDateTime getCheckInTime();
        LocalDate getSessionDate();
        LocalTime getStartTime();
    }

    /**
     * Lấy toàn bộ check-in của một nhóm giáo viên trong khoảng ngày — 1 query.
     *
     * <p>WHY tồn tại: {@code getTeacherMonthlyStats} cũ gọi
     * {@code existsByScheduleId} cho TỪNG buổi của TỪNG giáo viên → N×M query.</p>
     */
    @Query("""
            SELECT c.teacherId AS teacherId,
                   c.scheduleId AS scheduleId,
                   c.checkInTime AS checkInTime,
                   s.date AS sessionDate,
                   s.startTime AS startTime
            FROM CheckIn c
            JOIN c.schedule s
            WHERE c.teacherId IN :teacherIds
              AND s.date >= :from
              AND s.date <= :to
            """)
    List<TeacherCheckInRow> findRowsByTeacherIdsInRange(
            @Param("teacherIds") List<Integer> teacherIds,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
