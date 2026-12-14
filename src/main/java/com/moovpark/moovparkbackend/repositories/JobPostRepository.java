package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * WHY {@link JpaSpecificationExecutor} cho search public (thay vì 1 @Query có
 * nhiều filter nullable): pattern {@code (:param IS NULL OR cột = :param)} VỠ
 * trên PostgreSQL — PG không suy được kiểu của bind param khi so sánh với NULL,
 * request nào bỏ trống filter đều ăn 500 (sự cố prod 2026-08-03; truyền ĐỦ 5
 * filter thì 200, thiếu 1 cái là 500). Specification chỉ thêm predicate cho
 * filter thật sự có giá trị nên KHÔNG bao giờ bind một param null.
 * Xem thêm AttendanceRepository#aggregateByStudentIdsInRange — cùng gotcha,
 * xử bằng cách tách method (ở đây 5 filter → 32 tổ hợp, không tách được).
 */
@Repository
public interface JobPostRepository extends JpaRepository<JobPost, Integer>,
        JpaSpecificationExecutor<JobPost> {

    Optional<JobPost> findByIdAndPartnerId(Integer id, Integer partnerId);

    Page<JobPost> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId, Pageable pageable);

    /** Root thấy tin của chính root + mọi chi nhánh trực thuộc; branch chỉ truyền id của mình. */
    @Query("""
            SELECT jp FROM JobPost jp
            WHERE jp.partnerId = :callerId
               OR jp.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :callerId)
            ORDER BY jp.createdAt DESC
            """)
    Page<JobPost> findVisibleToCaller(@Param("callerId") Integer callerId, Pageable pageable);

    @Query("""
            SELECT jp FROM JobPost jp
            WHERE jp.id = :id
              AND (jp.partnerId = :callerId
                   OR jp.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :callerId))
            """)
    Optional<JobPost> findOwnedOrChildJobPost(@Param("id") Integer id, @Param("callerId") Integer callerId);

    /** Quota usage — v1: partnerId trong JobPost LUÔN là root (chưa mở delegation). */
    long countByPartnerId(Integer partnerId);

    /** Quota usage tin PUBLISHED — trần 20 tin chỉ tính tin đang đăng, DRAFT không tính. */
    long countByPartnerIdAndStatus(Integer partnerId, JobPostStatus status);

    /** Quota usage tin "gấp" PUBLISHED — trần 5 tin, subset của countByPartnerIdAndStatus. */
    long countByPartnerIdAndStatusAndUrgentTrue(Integer partnerId, JobPostStatus status);

    @Query("""
            SELECT COUNT(jp) FROM JobPost jp
            WHERE jp.status = :status
              AND (jp.partnerId = :rootId
                   OR jp.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            """)
    long countInRootScopeByStatus(@Param("rootId") Integer rootId, @Param("status") JobPostStatus status);

    @Query("""
            SELECT COUNT(jp) FROM JobPost jp
            WHERE jp.status = :status AND jp.urgent = true
              AND (jp.partnerId = :rootId
                   OR jp.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            """)
    long countUrgentInRootScopeByStatus(@Param("rootId") Integer rootId, @Param("status") JobPostStatus status);

    boolean existsBySlug(String slug);

    Optional<JobPost> findBySlug(String slug);

    Optional<JobPost> findBySlugAndStatus(String slug, JobPostStatus status);

    List<JobPost> findBySlugInAndStatus(java.util.Collection<String> slugs, JobPostStatus status);

    /**
     * "Việc làm cùng trung tâm" trên trang chi tiết tin — các tin PUBLISHED khác
     * của cùng partner, trừ chính tin đang xem. Pageable để giới hạn số dòng
     * (sidebar chỉ hiện vài tin) và sắp theo tin mới đăng trước.
     */
    Page<JobPost> findByPartnerIdAndStatusAndSlugNot(
            Integer partnerId, JobPostStatus status, String slug, Pageable pageable);

    /**
     * "Nhà tuyển dụng nổi bật" trên trang chủ talent (spec Phần 4.1) — trung tâm
     * ĐANG có tin PUBLISHED, xếp theo số tin đang mở giảm dần. Không cần cột
     * "featured" riêng: đang có tin tuyển dụng thật SỰ là tín hiệu nổi bật hơn
     * bất kỳ cờ đánh dấu tay nào.
     */
    @Query("""
            SELECT jp.partnerId AS partnerId, COUNT(jp) AS jobCount
            FROM JobPost jp
            WHERE jp.status = :status
            GROUP BY jp.partnerId
            ORDER BY COUNT(jp) DESC
            """)
    List<PartnerJobCount> findPartnerJobCounts(@Param("status") JobPostStatus status, Pageable pageable);

    interface PartnerJobCount {
        Integer getPartnerId();
        long getJobCount();
    }

    // ──────────────────── Talent Lite + duyệt tin ────────────────────

    /** Hạn mức Lite: đếm tin đang chiếm suất (PUBLISHED + PENDING_REVIEW). */
    /** Tin đang tuyển công khai (PUBLISHED, chưa hết hạn) của trung tâm và các chi nhánh của nó. */
    @Query("""
        select count(j) from JobPost j where j.status = com.moovpark.moovparkbackend.models.enums.JobPostStatus.PUBLISHED
        and (j.expiresAt is null or j.expiresAt > :now)
        and (j.partnerId = :partnerId or j.partnerId in (select p.id from Partner p where p.parentId = :partnerId))
        """)
    long countPublicJobs(@Param("partnerId") Integer partnerId, @Param("now") java.time.LocalDateTime now);

    /** Tin chưa được backfill bộ lọc (search_text trống) — TalentJobBackfillRunner xử lý theo lô. */
    List<JobPost> findBySearchTextIsNullOrderByIdAsc(org.springframework.data.domain.Pageable pageable);

    long countByPartnerIdAndStatusIn(Integer partnerId, java.util.Collection<JobPostStatus> statuses);

    /** Tin PUBLISHED đã quá hạn — job nightly đóng theo lô. */
    List<JobPost> findByStatusAndExpiresAtBefore(JobPostStatus status, java.time.LocalDateTime now,
                                                 org.springframework.data.domain.Pageable pageable);

    /** Tin PUBLISHED sắp hết hạn (trong (now, until]) chưa được nhắc. */
    List<JobPost> findByStatusAndExpiresAtBetweenAndExpiryRemindedAtIsNull(
            JobPostStatus status, java.time.LocalDateTime from, java.time.LocalDateTime until,
            org.springframework.data.domain.Pageable pageable);

    /** Tin Gấp đang chạy (chưa quá hạn) của một đơn vị, trừ tin {@code excludedId}. */
    @Query("""
            select count(j) from JobPost j where j.partnerId = :partnerId and j.urgent = true and j.status in :statuses
            and j.id <> :excludedId and (j.expiresAt is null or j.expiresAt > :now)
            """)
    long countActiveUrgent(@Param("partnerId") Integer partnerId,
                           @Param("statuses") java.util.Collection<JobPostStatus> statuses,
                           @Param("excludedId") Integer excludedId, @Param("now") java.time.LocalDateTime now);

    /** DUPLICATE_CONTENT: tin KHÁC (của bất kỳ đơn vị nào) cùng mô tả chuẩn hoá, tạo trong cửa sổ thời gian. */
    @Query("""
            SELECT COUNT(jp) > 0 FROM JobPost jp
            WHERE jp.contentHash = :hash AND jp.id <> :selfId
              AND jp.status IN :statuses AND jp.createdAt >= :since
            """)
    boolean existsDuplicateContent(@Param("hash") String hash, @Param("selfId") Integer selfId,
                                   @Param("statuses") java.util.Collection<JobPostStatus> statuses,
                                   @Param("since") java.time.LocalDateTime since);

    /** Hàng duyệt admin: lọc theo trạng thái, cũ nhất lên trước để xử lý theo thứ tự gửi. */
    Page<JobPost> findByStatusOrderByUpdatedAtAsc(JobPostStatus status, Pageable pageable);
}
