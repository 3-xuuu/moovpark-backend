package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RegistrationRequestRepository extends JpaRepository<RegistrationRequest, Integer> {

    @Query("SELECT r FROM RegistrationRequest r WHERE r.partnerId = :partnerId OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<RegistrationRequest> findByPartnerId(@Param("partnerId") Integer partnerId);

    /**
     * Khoá row TRƯỚC khi tự động xác nhận thanh toán online (webhook) — chống
     * 2 nguồn xác nhận (2 lần webhook, hoặc webhook × staff xác nhận tay)
     * cùng transition PAID→CONFIRMED 1 registration, dẫn tới cấp MoovPass +
     * ghi ledger 2 lần. Mirror InvoiceSubscriptionRepository.findByOrderIdForUpdate
     * — PHẢI là lần chạm DB đầu tiên tới row này trong transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RegistrationRequest r WHERE r.id = :id")
    Optional<RegistrationRequest> findByIdForUpdate(@Param("id") Integer id);

    List<RegistrationRequest> findByStudentId(Integer studentId);

    /**
     * Lấy cặp (id đơn, studentId) cho cả danh sách học sinh — 1 query.
     *
     * <p>WHY chỉ 2 cột thay vì entity: {@code getStudentRegistrationStats} cần
     * đúng 2 thứ — số đơn / học sinh, và tập id đơn để đếm hoá đơn qua
     * {@code findByRegistrationRequestIdIn}. Kéo cả entity (kèm student, class,
     * parent) chỉ để {@code .size()} như code cũ là lãng phí thuần.</p>
     */
    @Query("""
            SELECT r.id AS registrationId, r.studentId AS studentId
            FROM RegistrationRequest r
            WHERE r.studentId IN :studentIds
            """)
    List<RegistrationOfStudent> findIdsByStudentIdIn(@Param("studentIds") List<Integer> studentIds);

    interface RegistrationOfStudent {
        Integer getRegistrationId();
        Integer getStudentId();
    }

    boolean existsByStudentIdAndClassId(Integer studentId, Integer classId);

    /**
     * Kiểm trùng đăng ký: đơn đã bị từ chối / huỷ KHÔNG chặn đăng ký lại cùng lớp.
     * Trước đây dùng {@link #existsByStudentIdAndClassId} nên bị từ chối một lần là không đăng ký lại được nữa.
     */
    boolean existsByStudentIdAndClassIdAndStatusNotIn(Integer studentId, Integer classId,
            java.util.Collection<com.moovpark.moovparkbackend.models.enums.RegistrationStatus> statuses);

    /** Số lời mời chỗ trống còn hạn của lớp — chỗ đang giữ cho người trong hàng chờ, tính vào sĩ số. */
    @Query("""
            SELECT COUNT(r) FROM RegistrationRequest r
            WHERE r.classId = :classId
              AND r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
              AND r.waitlistOfferExpiresAt IS NOT NULL AND r.waitlistOfferExpiresAt > :now
            """)
    long countLiveOffersByClassId(@Param("classId") Integer classId, @Param("now") java.time.LocalDateTime now);

    /** Hàng chờ của lớp chưa được mời, đến trước ra trước. */
    @Query("""
            SELECT r FROM RegistrationRequest r
            WHERE r.classId = :classId
              AND r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
              AND r.waitlistOfferExpiresAt IS NULL
            ORDER BY r.createdAt ASC, r.id ASC
            """)
    List<RegistrationRequest> findQueuedByClassId(@Param("classId") Integer classId);

    /** TC-B-08: waitlisted registrations of the class that come before this one (oldest first). */
    @Query("""
            SELECT COUNT(r) FROM RegistrationRequest r
            WHERE r.classId = :classId
              AND r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
              AND (r.createdAt < :createdAt OR (r.createdAt = :createdAt AND r.id < :id))
            """)
    long countQueuedAhead(@Param("classId") Integer classId, @Param("createdAt") java.time.LocalDateTime createdAt,
                          @Param("id") Integer id);

    /**
     * TC-B-03: names of the student's other classes (enrolled, or approved and awaiting payment) with a scheduled
     * session from {@code from} on that overlaps one of {@code classId}.
     */
    @Query("""
            SELECT DISTINCT c.className FROM ClassSchedule mine, ClassSchedule other, ClassEntity c
            WHERE mine.classId = :classId AND other.classId <> :classId AND c.id = other.classId
              AND mine.status = com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED
              AND other.status = com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED
              AND mine.date >= :from AND other.date = mine.date
              AND other.startTime < mine.endTime AND other.endTime > mine.startTime
              AND (other.classId IN (SELECT sc.classId FROM StudentClass sc
                                     WHERE sc.studentId = :studentId AND sc.isWithdrawn = false)
                   OR other.classId IN (SELECT r.classId FROM RegistrationRequest r
                                        WHERE r.studentId = :studentId
                                          AND r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.PAID))
            """)
    List<String> findClashingClassNames(@Param("studentId") Integer studentId, @Param("classId") Integer classId,
                                        @Param("from") java.time.LocalDate from);

    /** Lời mời quá hạn mà chưa nhận. */
    @Query("""
            SELECT r.id FROM RegistrationRequest r
            WHERE r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
              AND r.waitlistOfferExpiresAt IS NOT NULL AND r.waitlistOfferExpiresAt < :now
            """)
    List<Integer> findLapsedOfferIds(@Param("now") java.time.LocalDateTime now);

    /** Lớp còn người chờ chưa được mời — job quét để mời khi có chỗ. */
    @Query("""
            SELECT DISTINCT r.classId FROM RegistrationRequest r
            WHERE r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
              AND r.waitlistOfferExpiresAt IS NULL
            """)
    List<Integer> findClassIdsWithQueue();

    /** Số chỗ đang giữ theo lớp cho cả lô: đơn đã duyệt chờ tiền + lời mời còn hạn. Mỗi dòng [classId, count]. */
    @Query("""
            SELECT r.classId, COUNT(r) FROM RegistrationRequest r
            WHERE r.classId IN :classIds
              AND (r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.PAID
                   OR (r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
                       AND r.waitlistOfferExpiresAt IS NOT NULL AND r.waitlistOfferExpiresAt > :now))
            GROUP BY r.classId
            """)
    List<Object[]> countHeldGroupedByClassIdIn(@Param("classIds") java.util.Collection<Integer> classIds,
                                               @Param("now") java.time.LocalDateTime now);

    /** Đơn đã duyệt chờ tiền mà quá hạn giữ chỗ — job hằng giờ nhả chỗ. */
    @Query("""
            SELECT r.id FROM RegistrationRequest r
            WHERE r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.PAID
              AND r.holdExpiresAt IS NOT NULL AND r.holdExpiresAt < :now
            ORDER BY r.holdExpiresAt ASC
            """)
    List<Integer> findExpiredHoldIds(@Param("now") java.time.LocalDateTime now);

    /** Đơn của lớp chưa ngã ngũ (chờ duyệt, chờ tiền, hàng chờ) — dọn khi trung tâm huỷ lớp. */
    @Query("""
            SELECT r FROM RegistrationRequest r
            WHERE r.classId = :classId
              AND r.status IN (com.moovpark.moovparkbackend.models.enums.RegistrationStatus.PENDING,
                               com.moovpark.moovparkbackend.models.enums.RegistrationStatus.PAID,
                               com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED)
            ORDER BY r.id ASC
            """)
    List<RegistrationRequest> findOpenByClassId(@Param("classId") Integer classId);

    long countByClassIdAndStatusIn(Integer classId,java.util.Collection<RegistrationStatus> statuses);
    boolean existsByIdAndStatusIn(Integer id,java.util.Collection<RegistrationStatus> statuses);

    /** Số đơn của lớp theo trạng thái — PAID = chỗ đang giữ chờ tiền, tính vào sĩ số. */
    long countByClassIdAndStatus(Integer classId, com.moovpark.moovparkbackend.models.enums.RegistrationStatus status);

    @Query("SELECT r FROM RegistrationRequest r " +
           "JOIN FETCH r.student s " +
           "JOIN FETCH r.classEntity c " +
           "LEFT JOIN FETCH r.parent p " +
           "LEFT JOIN FETCH r.partner " +
           "WHERE r.partnerId = :partnerId " +
           "   OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId) " +
           "ORDER BY r.createdAt DESC")
    List<RegistrationRequest> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    // ==========================================================
    // PAGINATED LISTING — 2-query pattern
    // ==========================================================

    /**
     * STEP 1: Page request IDs theo partnerId + optional search (student/parent/class name).
     *
     * WHY scope partnerId OR partnerId IN parent_id?
     *   → Giu wire-compat voi findByPartnerId: Center/Complex caller (parent partner)
     *     thay registration cua tat ca zone con. Zone caller chi thay cua minh.
     */
    @Query("""
            SELECT r.id FROM RegistrationRequest r
            LEFT JOIN r.student s
            LEFT JOIN r.classEntity c
            LEFT JOIN r.parent par
            WHERE (r.partnerId = :partnerId
                   OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(c.className) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(par.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageRequestIds(
            @Param("partnerId") Integer partnerId,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            SELECT r FROM RegistrationRequest r
            JOIN FETCH r.student
            JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.parent
            WHERE r.id IN :ids
            ORDER BY r.createdAt DESC
            """)
    List<RegistrationRequest> findWithDetailsByIdIn(@Param("ids") List<Integer> ids);

    // ──────────────────── Executive Dashboard (docs/EXECUTIVE_DASHBOARD_PLAN.md) ────────────────────

    /**
     * So dang ky moi vao lop (status=CONFIRMED) theo branch, ca ky hien tai lan
     * ky truoc trong 1 round-trip (FILTER) — 1 trong 2 nguon cua
     * EnrollmentMetricProvider (nguon con lai: RevenueLedgerRepository.aggregateReversalCountByBranch
     * cho tin hieu churn). Tach 2 query thay vi UNION/OUTER JOIN 2 bang khong
     * chung khoa tu nhien — 2 query ro rang hon 1 query gion.
     * <p>
     * WHY partner_id truc tiep (khong can COALESCE nhu RevenueLedger): moi
     * registration luon thuoc ve 1 zone/branch cu the (partner_id NOT NULL o
     * entity) — khong co "root bucket" nhu doanh thu MoovPass standalone.
     */
    @Query(value = """
            SELECT r.partner_id                                                              AS branchId,
                   COUNT(*) FILTER (WHERE r.confirmed_at BETWEEN :from AND :to)               AS curValue,
                   COUNT(*) FILTER (WHERE r.confirmed_at BETWEEN :prevFrom AND :prevTo)       AS prevValue
            FROM registration_requests r
            WHERE r.partner_id IN (:branchIds)
              AND r.status = 'CONFIRMED'
              AND r.confirmed_at BETWEEN :prevFrom AND :to
            GROUP BY r.partner_id
            """, nativeQuery = true)
    List<BranchCountRow> countNewConfirmedByBranch(
            @Param("branchIds") List<Integer> branchIds,
            @Param("prevFrom") java.time.LocalDateTime prevFrom,
            @Param("from") java.time.LocalDateTime from,
            @Param("to") java.time.LocalDateTime to,
            @Param("prevTo") java.time.LocalDateTime prevTo
    );

    /** Projection dem: [branchId, curValue, prevValue]. */
    interface BranchCountRow {
        Integer getBranchId();
        Long getCurValue();
        Long getPrevValue();
    }

    interface BranchTrendRow {
        Integer getBranchId();
        java.time.LocalDate getBucket();
        Long getValue();
    }

    @Query(value = """
            SELECT r.partner_id AS branchId,
                   CAST(date_trunc(:granularity, r.confirmed_at) AS date) AS bucket,
                   COUNT(*) AS value
            FROM registration_requests r
            WHERE r.partner_id IN (:branchIds)
              AND r.status = 'CONFIRMED'
              AND r.confirmed_at BETWEEN :from AND :to
            GROUP BY 1, 2
            ORDER BY bucket, branchId
            """, nativeQuery = true)
    List<BranchTrendRow> confirmedTrend(
            @Param("branchIds") List<Integer> branchIds,
            @Param("from") java.time.LocalDateTime from,
            @Param("to") java.time.LocalDateTime to,
            @Param("granularity") String granularity);
}
