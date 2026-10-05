package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Review;
import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Integer> {

    interface SatisfactionReadinessRow {
        Integer getBranchId();
        Long getTotalRatings();
        Long getCommentCount();
        Long getLowRatingCount();
        Long getRatingSum();
        Double getAverageRating();
    }

    @Query(value = """
            SELECT COALESCE(r.branch_id, r.partner_id) AS branchId,
                   COUNT(*) AS totalRatings,
                   COUNT(*) FILTER (WHERE NULLIF(BTRIM(r.comment), '') IS NOT NULL) AS commentCount,
                   COUNT(*) FILTER (WHERE r.rating <= 2) AS lowRatingCount,
                   COALESCE(SUM(r.rating), 0) AS ratingSum,
                   AVG(r.rating) AS averageRating
            FROM reviews r
            WHERE r.partner_id = :rootId
              AND (:branchId IS NULL OR r.branch_id = :branchId)
              AND r.created_at >= :from
              AND r.created_at < :toExclusive
            GROUP BY COALESCE(r.branch_id, r.partner_id)
            ORDER BY branchId
            """, nativeQuery = true)
    List<SatisfactionReadinessRow> satisfactionReadiness(
            @Param("rootId") Integer rootId,
            @Param("branchId") Integer branchId,
            @Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive);

    interface BranchPeriodRatingRow {
        Integer getBranchId();
        Double getCurValue();
        Double getPrevValue();
    }

    interface BranchTrendRow {
        Integer getBranchId();
        java.time.LocalDate getBucket();
        Double getValue();
    }

    @Query(value = """
            SELECT r.branch_id AS branchId,
                   CAST(date_trunc(:granularity, r.created_at) AS date) AS bucket,
                   AVG(r.rating) AS value
            FROM reviews r
            WHERE r.branch_id IN (:branchIds)
              AND r.created_at BETWEEN :from AND :to
            GROUP BY 1, 2
            ORDER BY bucket, branchId
            """, nativeQuery = true)
    List<BranchTrendRow> ratingTrend(@Param("branchIds") List<Integer> branchIds,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("granularity") String granularity);

    @Query(value = """
            SELECT r.branch_id AS branchId,
                   AVG(r.rating) FILTER (WHERE r.created_at BETWEEN :from AND :to) AS curValue,
                   AVG(r.rating) FILTER (WHERE r.created_at BETWEEN :prevFrom AND :prevTo) AS prevValue
            FROM reviews r
            WHERE r.branch_id IN (:branchIds)
              AND r.created_at BETWEEN :prevFrom AND :to
            GROUP BY r.branch_id
            """, nativeQuery = true)
    List<BranchPeriodRatingRow> aggregateRatingByBranch(
            @Param("branchIds") List<Integer> branchIds,
            @Param("prevFrom") LocalDateTime prevFrom,
            @Param("prevTo") LocalDateTime prevTo,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /** Review hien tai cua 1 con cho 1 target (upsert + hien lai khi mo lai). */
    Optional<Review> findByParentIdAndStudentIdAndTargetTypeAndTargetId(
            Integer parentId, Integer studentId, ReviewTargetType targetType, Integer targetId);

    /** List review cua 1 target (teacher/admin xem), moi nhat truoc. */
    List<Review> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(
            ReviewTargetType targetType, Integer targetId);

    /** List review nhieu target cung loai (vd mọi lớp/buổi của 1 GV). */
    List<Review> findByTargetTypeAndTargetIdInOrderByCreatedAtDesc(
            ReviewTargetType targetType, List<Integer> targetIds);

    /** Aggregate: {avg, count} cho 1 target. avg null khi chua co review. */
    @Query("""
            SELECT AVG(r.rating) AS avg, COUNT(r) AS cnt
            FROM Review r WHERE r.targetType = :type AND r.targetId = :targetId
            """)
    RatingAgg aggregateForTarget(@Param("type") ReviewTargetType type, @Param("targetId") Integer targetId);

    /** Toan bo review cua 1 root tenant (admin dashboard), moi nhat truoc. */
    List<Review> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    @Query(value = """
            SELECT r.* FROM reviews r
            WHERE r.partner_id = :rootId
              AND r.created_at >= :from
              AND NULLIF(BTRIM(r.comment), '') IS NOT NULL
              AND NOT EXISTS (
                  SELECT 1
                  FROM satisfaction_feedback_classifications c
                  WHERE c.source_type = 'REVIEW'
                    AND c.source_id = CAST(r.id AS TEXT)
              )
            ORDER BY r.created_at, r.id
            """, nativeQuery = true)
    List<Review> findUnclassifiedSatisfactionCandidates(@Param("rootId") Integer rootId,
                                                         @Param("from") LocalDateTime from,
                                                         Pageable pageable);

    @Query("""
            SELECT r FROM Review r
            WHERE r.studentId IN :studentIds
              AND r.partnerId = :rootTenantId
              AND r.createdAt >= :from
            ORDER BY r.createdAt DESC
            """)
    List<Review> findChurnRiskEvidenceInRoot(
            @Param("studentIds") List<Integer> studentIds,
            @Param("rootTenantId") Integer rootTenantId,
            @Param("from") LocalDateTime from);

    @Query("""
            SELECT r FROM Review r
            WHERE r.studentId IN :studentIds
              AND r.partnerId = :rootTenantId
              AND r.branchId = :branchId
              AND r.createdAt >= :from
            ORDER BY r.createdAt DESC
            """)
    List<Review> findChurnRiskEvidenceInBranch(
            @Param("studentIds") List<Integer> studentIds,
            @Param("rootTenantId") Integer rootTenantId,
            @Param("branchId") Integer branchId,
            @Param("from") LocalDateTime from);

    /**
     * Review admin 1 partner duoc xem: root (partner_id) thay toan bo cay; zone
     * (branch_id) thay review thuoc lop/buoi/GV cua minh.
     */
    @Query("""
            SELECT r FROM Review r
            WHERE r.partnerId = :pid OR r.branchId = :pid
            ORDER BY r.createdAt DESC
            """)
    List<Review> findVisibleToPartner(@Param("pid") Integer pid);

    /** Projection cho aggregate avg/count. */
    interface RatingAgg {
        Double getAvg();
        Long getCnt();
    }
}
