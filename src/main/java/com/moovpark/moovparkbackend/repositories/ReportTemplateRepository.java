package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportTemplate;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
