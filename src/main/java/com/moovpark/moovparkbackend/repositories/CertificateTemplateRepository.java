package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CertificateTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * CertificateTemplateRepository — scope theo rootTenantId (Complex/Center),
 * giống ReportTemplateRepository: 1 bộ mẫu dùng chung toàn pool.
 */
@Repository
public interface CertificateTemplateRepository extends JpaRepository<CertificateTemplate, Integer> {

    List<CertificateTemplate> findByRootTenantIdOrderByCreatedAtDesc(Integer rootTenantId);

    List<CertificateTemplate> findByRootTenantIdAndStatusOrderByCreatedAtDesc(Integer rootTenantId, String status);

    Optional<CertificateTemplate> findByIdAndRootTenantId(Integer id, Integer rootTenantId);
}
