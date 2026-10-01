package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportTemplate;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * ReportTemplateRepository — sau V20260516 anchor theo rootTenantId.
 *
 * <p>WHY: Template chuan hoa cho ca Complex de teacher cross-zone dung 1 bo
 * nhat quan; Admin tao 1 lan, moi teacher trong pool deu thay.</p>
 */
@Repository
public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, Integer> {

    List<ReportTemplate> findByRootTenantId(Integer rootTenantId);

    /**
     * Lọc theo trạng thái — teacher app chỉ được thấy template PUBLISHED (đã
     * phát hành), không lộ DRAFT đang soạn dở. Admin web vẫn dùng
     * {@link #findByRootTenantId} để thấy cả nháp + đã phát hành.
     */
    List<ReportTemplate> findByRootTenantIdAndStatus(Integer rootTenantId, String status);

    List<ReportTemplate> findByCourseId(Integer courseId);

    List<ReportTemplate> findByRootTenantIdAndCourseId(Integer rootTenantId, Integer courseId);

    Optional<ReportTemplate> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    /**
     * Detail kèm sections (1 bag). KHÔNG fetch luôn {@code sections.criteria}
     * trong cùng EntityGraph: Hibernate cấm JOIN FETCH ≥2 bag (List) lồng nhau
     * cùng 1 SQL → {@code MultipleBagFetchException}.
     *
     * <p>WHY chỉ fetch sections: tránh tích Descartes. {@code criteria} được nạp
     * lazy nhưng có {@code @BatchSize} ({@link com.moovpark.moovparkbackend.models.ReportTemplateSection})
     * → khi map DTO trong transaction, Hibernate gom thành 1 câu
     * {@code WHERE section_id IN (...)} thay vì N+1. Tổng cộng 2 query, giữ
     * nguyên thứ tự {@code @OrderBy}.</p>
     */
    @EntityGraph(attributePaths = {"sections"})
    Optional<ReportTemplate> findWithSectionsByIdAndRootTenantId(Integer id, Integer rootTenantId);

    @EntityGraph(attributePaths = {"sections"})
    List<ReportTemplate> findWithSectionsByIdInAndRootTenantId(List<Integer> ids, Integer rootTenantId);

    // ──────────────── Branch delegation (P4) scope queries ────────────────
    // root caller (branchId null) -> chỉ mẫu trung tâm; zone caller -> mẫu zone + fallback root.

    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.rootTenantId = :root AND (t.branchId IS NULL OR t.branchId = :branchId)
            """)
    List<ReportTemplate> findInScope(@Param("root") Integer root, @Param("branchId") Integer branchId);

    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.rootTenantId = :root AND (t.branchId IS NULL OR t.branchId = :branchId)
              AND t.status = :status
            """)
    List<ReportTemplate> findInScopeByStatus(@Param("root") Integer root,
                                             @Param("branchId") Integer branchId,
                                             @Param("status") String status);

    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.rootTenantId = :root AND (t.branchId IS NULL OR t.branchId = :branchId)
              AND t.courseId = :courseId
            """)
    List<ReportTemplate> findInScopeByCourse(@Param("root") Integer root,
                                             @Param("branchId") Integer branchId,
                                             @Param("courseId") Integer courseId);

    // ── Teacher multi-branch: mẫu trung tâm (branch NULL) + mẫu các zone teacher ĐƯỢC PHÂN CÔNG ──
    // WHY tách khỏi findByRootTenantId (allBranches cũ): allBranches trả MỌI mẫu của
    //   MỌI zone trong complex → teacher thấy cả zone không dạy (leak). Bộ query này
    //   giới hạn branchId ∈ {các zone ACTIVE-assigned}, vẫn giữ fallback mẫu trung tâm.

    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.rootTenantId = :root AND (t.branchId IS NULL OR t.branchId IN :branchIds)
            """)
    List<ReportTemplate> findInBranches(@Param("root") Integer root,
                                        @Param("branchIds") List<Integer> branchIds);

    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.rootTenantId = :root AND (t.branchId IS NULL OR t.branchId IN :branchIds)
              AND t.status = :status
            """)
    List<ReportTemplate> findInBranchesByStatus(@Param("root") Integer root,
                                                @Param("branchIds") List<Integer> branchIds,
                                                @Param("status") String status);

    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.rootTenantId = :root AND (t.branchId IS NULL OR t.branchId IN :branchIds)
              AND t.courseId = :courseId
            """)
    List<ReportTemplate> findInBranchesByCourse(@Param("root") Integer root,
                                                @Param("branchIds") List<Integer> branchIds,
                                                @Param("courseId") Integer courseId);

    /** OWN scope (update/delete flat): chặn zone sửa mẫu trung tâm / zone anh em. */
    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.id = :id AND t.rootTenantId = :root
              AND ((:branchId IS NULL AND t.branchId IS NULL) OR t.branchId = :branchId)
            """)
    Optional<ReportTemplate> findByIdAndOwnScope(@Param("id") Integer id,
                                                 @Param("root") Integer root,
                                                 @Param("branchId") Integer branchId);

    /** OWN scope + sections (updateStructured): guard quyền sửa cho mẫu có cấu trúc. */
    @EntityGraph(attributePaths = {"sections"})
    @Query("""
            SELECT t FROM ReportTemplate t
            WHERE t.id = :id AND t.rootTenantId = :root
              AND ((:branchId IS NULL AND t.branchId IS NULL) OR t.branchId = :branchId)
            """)
    Optional<ReportTemplate> findWithSectionsByIdAndOwnScope(@Param("id") Integer id,
                                                             @Param("root") Integer root,
                                                             @Param("branchId") Integer branchId);
}
