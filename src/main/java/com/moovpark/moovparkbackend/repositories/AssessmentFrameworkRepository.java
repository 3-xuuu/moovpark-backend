package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AssessmentFramework;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AssessmentFrameworkRepository extends JpaRepository<AssessmentFramework, Integer> {

    Optional<AssessmentFramework> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    /** Mọi phiên bản của trung tâm, khung mới cập nhật trước. */
    List<AssessmentFramework> findByRootTenantIdOrderByUpdatedAtDescIdDesc(Integer rootTenantId);

    List<AssessmentFramework> findByLineageIdOrderByVersionDesc(UUID lineageId);

    @Query("SELECT COALESCE(MAX(f.version), 0) FROM AssessmentFramework f WHERE f.lineageId = :lineageId")
    int maxVersion(@Param("lineageId") UUID lineageId);

    List<AssessmentFramework> findByLineageIdAndStatus(UUID lineageId, FrameworkStatus status);

    List<AssessmentFramework> findByRootTenantIdAndStatus(Integer rootTenantId, FrameworkStatus status);
}
