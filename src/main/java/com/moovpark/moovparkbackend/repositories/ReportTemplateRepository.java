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

    List<ReportTemplate> findByCourseId(Integer courseId);

    List<ReportTemplate> findByRootTenantIdAndCourseId(Integer rootTenantId, Integer courseId);

    Optional<ReportTemplate> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    /**
     * Detail kèm sections + criteria. @EntityGraph fetch 2 cấp con trong 1 lần
     * load → tránh N+1 và LazyInitializationException khi map sang DTO ngoài
     * persistence context.
     */
    @EntityGraph(attributePaths = {"sections", "sections.criteria"})
    Optional<ReportTemplate> findWithSectionsByIdAndRootTenantId(Integer id, Integer rootTenantId);
}
