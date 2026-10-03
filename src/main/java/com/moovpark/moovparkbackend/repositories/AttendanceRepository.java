package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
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

    /**
     * [APP - Parent] Lịch sử điểm danh của 1 học sinh, mới nhất trước.
     *
     * <p>WHY {@code classSchedule.classEntity} trong EntityGraph: AttendanceResponse
     * (parent-facing) cần tên lớp + giờ học, cả hai đều nằm sau quan hệ lazy
     * {@code Attendance.classSchedule} rồi {@code ClassSchedule.classEntity}. Không
     * load kèm ở đây thì mỗi bản ghi trả về sẽ bắn thêm 2 query khi serialize.</p>
     */
    @EntityGraph(attributePaths = {"classSchedule", "classSchedule.classEntity"})
    List<Attendance> findWithDetailsByStudentIdAndSessionDateBetweenOrderBySessionDateDesc(
            Integer studentId, LocalDate fromDate, LocalDate toDate);

    // ══════════════════════════════════════════════════════════════
    //                   Aggregate cho báo cáo (2026-07-30)
    // ══════════════════════════════════════════════════════════════

    /**
     * Projection cho aggregate theo học sinh.
     *
     * <p>WHY interface projection thay vì {@code Object[]}: cast thủ công
     * {@code (AttendanceStatus) row[0]} như code cũ không type-safe và vỡ im lặng
     * nếu thứ tự SELECT thay đổi.</p>
     */
    interface StudentStatusCount {
        Integer getStudentId();
        AttendanceStatus getStatus();
        long getTotal();
    }

    /**
     * Đếm điểm danh theo (học sinh, trạng thái) cho CẢ danh sách học sinh trong 1 query.
     *
     * <p>WHY tồn tại: bản cũ {@code countByStudentIdGroupByStatus} chỉ nhận 1
     * studentId, nên {@code getStudentRegistrationStats} phải gọi nó trong vòng lặp
     * — 500 học sinh = 500 query. Method này thay toàn bộ vòng lặp đó bằng 1 lần
     * round-trip, và bản cũ đã được xoá.</p>
     */
    @Query("""
            SELECT a.studentId AS studentId, a.status AS status, COUNT(a) AS total
            FROM Attendance a
            WHERE a.studentId IN :studentIds
            GROUP BY a.studentId, a.status
            """)
    List<StudentStatusCount> aggregateByStudentIds(@Param("studentIds") List<Integer> studentIds);

    /**
     * Bản có giới hạn khoảng ngày của {@link #aggregateByStudentIds}.
     *
     * <p>WHY tách method riêng thay vì dùng param nullable: pattern
     * {@code (:from IS NULL OR a.sessionDate >= :from)} VỠ trên PostgreSQL
     * (không suy được kiểu của bind param trong so sánh với NULL). Hai method
     * tách bạch là cách duy nhất chạy đúng trên PG.</p>
     */
    @Query("""
            SELECT a.studentId AS studentId, a.status AS status, COUNT(a) AS total
            FROM Attendance a
            WHERE a.studentId IN :studentIds
              AND a.sessionDate >= :from
              AND a.sessionDate <= :to
            GROUP BY a.studentId, a.status
            """)
    List<StudentStatusCount> aggregateByStudentIdsInRange(
            @Param("studentIds") List<Integer> studentIds,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("""
            SELECT a FROM Attendance a
            WHERE a.studentId IN :studentIds
              AND a.partnerId IN :partnerIds
              AND a.sessionDate BETWEEN :from AND :to
            ORDER BY a.studentId ASC, a.sessionDate ASC, a.id ASC
            """)
    List<Attendance> findChurnRiskEvidence(
            @Param("studentIds") List<Integer> studentIds,
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /**
     * Điểm danh CỦA 1 HỌC SINH, ĐÚNG 1 LỚP, trong khoảng ngày — dùng cho nháp AI (plan AI_SERVICE
     * §7, review 2026-09-17): trước đây gộp TOÀN BỘ lịch sử của HS ở MỌI lớp, HS học 2 năm thì
     * báo cáo kỳ này bị lẫn dữ liệu 2 năm. Join ClassSchedule để lọc đúng lớp (Attendance không
     * có classId trực tiếp, chỉ có classScheduleId).
     */
    @Query("""
            SELECT a.studentId AS studentId, a.status AS status, COUNT(a) AS total
            FROM Attendance a JOIN ClassSchedule cs ON cs.id = a.classScheduleId
            WHERE a.studentId = :studentId
              AND cs.classId = :classId
              AND a.sessionDate >= :from
              AND a.sessionDate <= :to
            GROUP BY a.studentId, a.status
            """)
    List<StudentStatusCount> aggregateByStudentAndClassInRange(
            @Param("studentId") Integer studentId,
            @Param("classId") Integer classId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /**
     * Micro-note theo buổi (GV ghi 1 dòng lúc điểm danh, field `note`) — nguồn quan sát THẬT duy
     * nhất về học sinh giữa 2 kỳ báo cáo, cho nháp AI (plan AI_SERVICE §7, review 2026-09-17).
     * ORDER BY sessionDate để AI thấy đúng trình tự thời gian.
     */
    @Query("""
            SELECT a.note FROM Attendance a JOIN ClassSchedule cs ON cs.id = a.classScheduleId
            WHERE a.studentId = :studentId
              AND cs.classId = :classId
              AND a.sessionDate >= :from
              AND a.sessionDate <= :to
              AND a.note IS NOT NULL AND a.note <> ''
            ORDER BY a.sessionDate ASC
            """)
    List<String> findSessionNotesByStudentAndClassInRange(
            @Param("studentId") Integer studentId,
            @Param("classId") Integer classId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("""
            SELECT COUNT(DISTINCT a.classScheduleId) FROM Attendance a JOIN Partner p ON p.id = a.partnerId
            WHERE a.studentId = :studentId
              AND (p.id = :rootTenantId OR p.parentId = :rootTenantId)
              AND a.note IS NOT NULL AND TRIM(a.note) <> ''
            """)
    long countGrowthProfileNotesInRoot(
            @Param("studentId") Integer studentId,
            @Param("rootTenantId") Integer rootTenantId);

    @Query("""
            SELECT COUNT(DISTINCT a.classScheduleId) FROM Attendance a
            WHERE a.studentId = :studentId
              AND a.partnerId = :branchId
              AND a.note IS NOT NULL AND TRIM(a.note) <> ''
            """)
    long countGrowthProfileNotesInBranch(
            @Param("studentId") Integer studentId,
            @Param("branchId") Integer branchId);

    @Query("""
            SELECT a.note FROM Attendance a JOIN Partner p ON p.id = a.partnerId
            WHERE a.studentId = :studentId
              AND (p.id = :rootTenantId OR p.parentId = :rootTenantId)
              AND a.note IS NOT NULL AND TRIM(a.note) <> ''
            ORDER BY a.sessionDate ASC, a.id ASC
            """)
    List<String> findGrowthProfileNotesInRoot(
            @Param("studentId") Integer studentId,
            @Param("rootTenantId") Integer rootTenantId);

    @Query("""
            SELECT a.note FROM Attendance a
            WHERE a.studentId = :studentId
              AND a.partnerId = :branchId
              AND a.note IS NOT NULL AND TRIM(a.note) <> ''
            ORDER BY a.sessionDate ASC, a.id ASC
            """)
    List<String> findGrowthProfileNotesInBranch(
            @Param("studentId") Integer studentId,
            @Param("branchId") Integer branchId);
}
