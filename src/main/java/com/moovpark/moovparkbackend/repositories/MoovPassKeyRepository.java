package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface MoovPassKeyRepository extends JpaRepository<MoovPassKey, Integer> {

    Optional<MoovPassKey> findByKeyCode(String keyCode);

    List<MoovPassKey> findByPartnerId(Integer partnerId);

    // WHY: Quy về PartnerId duy nhất cho tất cả các loại trung tâm/đối tác.
    long countByPartnerId(Integer partnerId);

    @EntityGraph(attributePaths = {"scanLogs", "scanLogs.staff"})
    List<MoovPassKey> findWithScanLogsByPartnerId(Integer partnerId);

    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.studentId = :studentId OR k.parentId = :parentId
            """)
    List<MoovPassKey> findByStudentIdOrParentId(
            @Param("studentId") Integer studentId,
            @Param("parentId") Integer parentId
    );

    /**
     * [APP] Tất cả thẻ MoovPass thuộc về 1 parent — dùng cho màn hình "Thẻ của tôi".
     * <p>WHY JOIN FETCH student + classEntity: card list hiển thị student name
     * và class name ở UI, tránh N+1.</p>
     */
    @EntityGraph(attributePaths = {"student", "classEntity"})
    List<MoovPassKey> findByParentIdOrderByGeneratedAtDesc(Integer parentId);

    boolean existsByKeyCode(String keyCode);

    /**
     * WHY: Truy pass bundled của 1 registration — dùng cho:
     *   - Guard idempotent (đã issue rồi thì skip, tránh double-issue).
     *   - Flow revoke khi registration CANCEL.
     */
    List<MoovPassKey> findByRegistrationRequestId(Integer registrationRequestId);

    boolean existsByRegistrationRequestId(Integer registrationRequestId);

    /** WHY: Resend email cần lấy chính xác các key đã generate cho 1 GuestOrder. */
    List<MoovPassKey> findAllByGuestOrderIdOrderByIdAsc(Integer guestOrderId);

    /**
     * WHY: Center-aware query — center sees all keys under its children too.
     * Used when Partner.type == CENTER.
     */
    @EntityGraph(attributePaths = {"student", "parent", "classEntity", "scanLogs", "scanLogs.staff"})
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.partnerId IN :partnerIds
            ORDER BY k.generatedAt DESC
            """)
    List<MoovPassKey> findWithDetailsByPartnerIds(@Param("partnerIds") List<Integer> partnerIds);

    /**
     * Keys cho TINH DOANH THU dashboard — chi can field scalar (passType,
     * totalSessions, durationDays, partnerId, generatedAt) de {@code calculateKeyRevenue}.
     * <p>
     * <b>WHY KHONG dung findWithDetailsByPartnerIds:</b> method do co
     * {@code @EntityGraph} fetch student/parent/classEntity + collection
     * <b>scanLogs</b> (+ scanLogs.staff) VA khong loc ngay → keo TOAN BO key cua
     * chuoi voi cartesian join (key × scanLogs) roi filter ngay trong memory →
     * timeout o center nhieu data. Dashboard KHONG dung cac association nay.
     * <p>
     * <b>WHY loc ngay trong SQL:</b> chi quet key trong range, dung index
     * (partner_id, generated_at) thay vi tai het roi loc app-side. Khong
     * {@code @EntityGraph} → 1 bang duy nhat, khong join thua.
     */
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.partnerId IN :partnerIds
              AND k.generatedAt BETWEEN :from AND :to
            """)
    List<MoovPassKey> findForRevenueByPartnerIds(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("from") java.time.LocalDateTime from,
            @Param("to") java.time.LocalDateTime to);

    /** WHY: Single partner — normal partner sees only own keys. */
    @EntityGraph(attributePaths = {"student", "parent", "classEntity", "scanLogs", "scanLogs.staff"})
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.partnerId = :partnerId
               OR k.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY k.generatedAt DESC
            """)
    List<MoovPassKey> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    @EntityGraph(attributePaths = {"student", "parent", "classEntity", "partner"})
    List<MoovPassKey> findByIdIn(List<Integer> ids);

    // ──────────────────── System Admin Aggregate Queries ────────────────────

    /**
     * WHY: Dashboard revenue chart cần aggregate keys theo ngày.
     * Dùng JPQL COUNT + GROUP BY thay vì load all entities → O(1) memory.
     */
    @Query("""
            SELECT CAST(k.generatedAt AS LocalDate), COUNT(k)
            FROM MoovPassKey k
            WHERE k.generatedAt BETWEEN :from AND :to
            GROUP BY CAST(k.generatedAt AS LocalDate)
            ORDER BY CAST(k.generatedAt AS LocalDate)
            """)
    List<Object[]> countByDateRange(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /** WHY: Donut chart cần split theo passCategory (Entry vs Class). */
    @Query("""
            SELECT k.passCategory, COUNT(k)
            FROM MoovPassKey k
            WHERE k.generatedAt BETWEEN :from AND :to
            GROUP BY k.passCategory
            """)
    List<Object[]> countByCategoryAndDateRange(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /** WHY: Top centers bar chart — aggregate key count per partner. */
    @Query("""
            SELECT k.partnerId, COUNT(k)
            FROM MoovPassKey k
            WHERE k.generatedAt BETWEEN :from AND :to
            GROUP BY k.partnerId
            ORDER BY COUNT(k) DESC
            """)
    List<Object[]> countGroupByPartnerAndDateRange(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Query("""
            SELECT k.partnerId, COUNT(k)
            FROM MoovPassKey k
            WHERE k.partnerId IN :partnerIds AND k.generatedAt BETWEEN :from AND :to
            GROUP BY k.partnerId
            ORDER BY COUNT(k) DESC
            """)
    List<Object[]> countGroupByPartnerIdsAndDateRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    long countByGeneratedAtBetween(LocalDateTime from, LocalDateTime to);

    /**
     * WHY: Mobile dashboard cần "totalTickets" = số key phát hành cho partner trong range.
     * Center-aware: gộp cả keys của partner con (parent_id = partnerId).
     */
    @Query("""
            SELECT COUNT(k) FROM MoovPassKey k
            WHERE (k.partnerId = :partnerId
                   OR k.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND k.generatedAt BETWEEN :from AND :to
            """)
    long countByPartnerAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );
}
