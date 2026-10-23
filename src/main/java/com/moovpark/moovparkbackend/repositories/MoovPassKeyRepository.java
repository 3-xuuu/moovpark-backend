package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT k FROM MoovPassKey k WHERE k.id=:id")
    Optional<MoovPassKey> findByIdForUpdate(@Param("id") Integer id);

    /** Mọi thẻ của 1 HS (đếm scan cho báo cáo AI — plan AI_SERVICE §7). */
    List<MoovPassKey> findByStudentId(Integer studentId);

    /**
     * Thẻ theo buổi còn hiệu lực của (học viên, lớp), mới nhất trước, KHOÁ dòng. Sổ buổi học khoá thẻ trước khi ghi bút
     * toán để hai nguồn điểm danh (cổng + giáo viên) cùng lúc không cùng thấy "chưa tiêu buổi".
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.studentId = :studentId AND k.classId = :classId AND k.passType = 3 AND k.revokedAt IS NULL
            ORDER BY k.generatedAt DESC, k.id DESC
            """)
    List<MoovPassKey> findLiveSessionKeysForUpdate(@Param("studentId") Integer studentId,
                                                   @Param("classId") Integer classId);

    /** Cancellation includes frozen cards and locks them in the ordinary attendance lock order. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT k FROM MoovPassKey k WHERE k.studentId=:studentId AND k.classId=:classId AND k.passType=3
              AND (k.revokedAt IS NULL OR k.revokedReason='ENROLLMENT_FROZEN')
            ORDER BY k.generatedAt DESC, k.id DESC
            """)
    List<MoovPassKey> findCancellationSessionKeysForUpdate(@Param("studentId") Integer studentId,@Param("classId") Integer classId);

    // ════════════════════════ SERVER-SIDE LIST (paginated) ════════════════════════
    //
    // WHY native + repeat "isExpired": status (unused/used/expired/revoked) la GIA TRI
    //   TINH (MoovPassKey.computeStatus()) — KHONG phai cot. De paginate + filter status
    //   o SQL (khong tai het roi loc in-memory), phai dich nguyen van logic computeStatus
    //   sang predicate. Cac moc thoi gian (now UTC+7, shelf-life 30 ngay) duoc tinh o
    //   Java roi truyen :now/:shelfCutoff → SQL chi so sanh. Day Pass window 24h dung
    //   interval arithmetic cua Postgres (first_scan_at + duration_days * 1 day).
    //   ⚠️ NEU computeStatus() doi → phai sync 3 cho: query nay (filter) + stats query.
    //
    // isExpired = (usage het) OR (shelf-life het, chua quet) OR (Day Pass qua window 24h):
    //   k.remaining_sessions <= 0
    //   OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
    //   OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL
    //        AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)

    /**
     * Tim key theo scope tenant (root + zone con) + search + status + category, co phan trang.
     * <p>
     * Search (ILIKE, da wrap %..% o service) match: key_code / student / parent / class.
     * passCategory/passType null = bo qua. status null = tat ca. ORDER BY generated_at DESC.
     * <p>
     * WHY CAST(:param AS ...): Postgres native can ép kieu param nullable de tranh
     *   loi "could not determine data type of parameter".
     */
    @Query(value = """
            SELECT k.* FROM moov_pass_keys k
            LEFT JOIN students s ON s.id = k.student_id
            LEFT JOIN parents  p ON p.id = k.parent_id
            LEFT JOIN classes  c ON c.id = k.class_id
            WHERE (k.partner_id = :rootId OR k.partner_id IN (SELECT id FROM partners WHERE parent_id = :rootId))
              AND (CAST(:search AS text) IS NULL
                   OR k.key_code ILIKE CAST(:search AS text)
                   OR s.full_name ILIKE CAST(:search AS text)
                   OR p.full_name ILIKE CAST(:search AS text)
                   OR c.class_name ILIKE CAST(:search AS text))
              AND (CAST(:passCategory AS integer) IS NULL OR k.pass_category = CAST(:passCategory AS integer))
              AND (CAST(:passType AS integer) IS NULL OR k.pass_type = CAST(:passType AS integer))
              AND (CAST(:status AS text) IS NULL
                   OR (CAST(:status AS text) = 'revoked' AND k.revoked_at IS NOT NULL)
                   OR (CAST(:status AS text) = 'expired' AND k.revoked_at IS NULL AND (
                          k.remaining_sessions <= 0
                          OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                          OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)))
                   OR (CAST(:status AS text) = 'used' AND k.revoked_at IS NULL AND k.first_scan_at IS NOT NULL AND NOT (
                          k.remaining_sessions <= 0
                          OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                          OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)))
                   OR (CAST(:status AS text) = 'unused' AND k.revoked_at IS NULL AND k.first_scan_at IS NULL AND NOT (
                          k.remaining_sessions <= 0
                          OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                          OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now))))
            ORDER BY k.generated_at DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM moov_pass_keys k
            LEFT JOIN students s ON s.id = k.student_id
            LEFT JOIN parents  p ON p.id = k.parent_id
            LEFT JOIN classes  c ON c.id = k.class_id
            WHERE (k.partner_id = :rootId OR k.partner_id IN (SELECT id FROM partners WHERE parent_id = :rootId))
              AND (CAST(:search AS text) IS NULL
                   OR k.key_code ILIKE CAST(:search AS text)
                   OR s.full_name ILIKE CAST(:search AS text)
                   OR p.full_name ILIKE CAST(:search AS text)
                   OR c.class_name ILIKE CAST(:search AS text))
              AND (CAST(:passCategory AS integer) IS NULL OR k.pass_category = CAST(:passCategory AS integer))
              AND (CAST(:passType AS integer) IS NULL OR k.pass_type = CAST(:passType AS integer))
              AND (CAST(:status AS text) IS NULL
                   OR (CAST(:status AS text) = 'revoked' AND k.revoked_at IS NOT NULL)
                   OR (CAST(:status AS text) = 'expired' AND k.revoked_at IS NULL AND (
                          k.remaining_sessions <= 0
                          OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                          OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)))
                   OR (CAST(:status AS text) = 'used' AND k.revoked_at IS NULL AND k.first_scan_at IS NOT NULL AND NOT (
                          k.remaining_sessions <= 0
                          OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                          OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)))
                   OR (CAST(:status AS text) = 'unused' AND k.revoked_at IS NULL AND k.first_scan_at IS NULL AND NOT (
                          k.remaining_sessions <= 0
                          OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                          OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now))))
            """,
            nativeQuery = true)
    Page<MoovPassKey> searchKeys(
            @Param("rootId") Integer rootId,
            @Param("search") String search,
            @Param("status") String status,
            @Param("passCategory") Integer passCategory,
            @Param("passType") Integer passType,
            @Param("now") LocalDateTime now,
            @Param("shelfCutoff") LocalDateTime shelfCutoff,
            Pageable pageable);

    /**
     * KPI counts cho toan scope (KHONG phan trang) — card thong ke dashboard MoovPass.
     * Projection 1 dong: [total, unused, used, expired, entry, dayPass, sessionPass].
     * isExpired mirror computeStatus (xem comment searchKeys). Service map theo index.
     */
    @Query(value = """
            SELECT
              COUNT(*) AS total,
              COALESCE(SUM(CASE WHEN k.revoked_at IS NULL AND k.first_scan_at IS NULL AND NOT (
                     k.remaining_sessions <= 0
                     OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                     OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)) THEN 1 ELSE 0 END), 0) AS unused,
              COALESCE(SUM(CASE WHEN k.revoked_at IS NULL AND k.first_scan_at IS NOT NULL AND NOT (
                     k.remaining_sessions <= 0
                     OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                     OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)) THEN 1 ELSE 0 END), 0) AS used,
              COALESCE(SUM(CASE WHEN k.revoked_at IS NULL AND (
                     k.remaining_sessions <= 0
                     OR (k.pass_type IN (1,2) AND k.first_scan_at IS NULL AND k.generated_at < :shelfCutoff)
                     OR (k.pass_type = 2 AND k.first_scan_at IS NOT NULL AND k.first_scan_at + (GREATEST(k.duration_days,1) * INTERVAL '1 day') < :now)) THEN 1 ELSE 0 END), 0) AS expired,
              COALESCE(SUM(CASE WHEN k.pass_category = 1 THEN 1 ELSE 0 END), 0) AS entry,
              COALESCE(SUM(CASE WHEN k.pass_type = 2 THEN 1 ELSE 0 END), 0) AS day_pass,
              COALESCE(SUM(CASE WHEN k.pass_type = 3 THEN 1 ELSE 0 END), 0) AS session_pass
            FROM moov_pass_keys k
            WHERE (k.partner_id = :rootId OR k.partner_id IN (SELECT id FROM partners WHERE parent_id = :rootId))
            """, nativeQuery = true)
    List<Object[]> keyStats(
            @Param("rootId") Integer rootId,
            @Param("now") LocalDateTime now,
            @Param("shelfCutoff") LocalDateTime shelfCutoff);

    Optional<MoovPassKey> findByKeyCode(String keyCode);

    List<MoovPassKey> findByPartnerId(Integer partnerId);

    // WHY: Quy về PartnerId duy nhất cho tất cả các loại trung tâm/đối tác.
    long countByPartnerId(Integer partnerId);

    /** Bản batch của {@link #countByPartnerId}: [partnerId, count]. */
    @Query("SELECT k.partnerId, COUNT(k) FROM MoovPassKey k WHERE k.partnerId IN :ids GROUP BY k.partnerId")
    List<Object[]> countGroupedByPartnerIdIn(@Param("ids") java.util.Collection<Integer> ids);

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

    Optional<MoovPassKey> findByTrialBookingId(Integer trialBookingId);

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

    /**
     * Thẻ theo buổi của lớp LIÊN TỤC còn ≤ {@code threshold} buổi, học viên đang học, chưa nhắc trong đợt cạn này.
     * JOIN FETCH lớp để job lấy tên lớp mà không phát sinh thêm query.
     */
    @Query("""
            SELECT k FROM MoovPassKey k JOIN FETCH k.classEntity c
            WHERE k.passType = 3 AND k.revokedAt IS NULL AND k.studentId IS NOT NULL
              AND c.classMode = com.moovpark.moovparkbackend.models.enums.ClassMode.ROLLING
              AND k.remainingSessions <= :threshold AND k.lowBalanceNotifiedAt IS NULL
              AND EXISTS (SELECT 1 FROM StudentClass sc WHERE sc.studentId = k.studentId AND sc.classId = k.classId
                          AND sc.status = com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.ACTIVE)
            ORDER BY k.id
            """)
    List<MoovPassKey> findLowBalanceRollingKeys(@Param("threshold") int threshold);

    /** Thẻ đã nhắc nhưng số buổi đã vượt ngưỡng trở lại (đã nạp) — xoá dấu để lần cạn sau nhắc lại. */
    @Query("SELECT k FROM MoovPassKey k WHERE k.lowBalanceNotifiedAt IS NOT NULL AND k.remainingSessions > :threshold")
    List<MoovPassKey> findNotifiedAboveThreshold(@Param("threshold") int threshold);
}
