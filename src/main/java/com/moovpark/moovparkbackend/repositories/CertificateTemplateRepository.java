package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CertificateTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * CertificateTemplateRepository — scope theo rootTenantId (Complex/Center).
 * Branch delegation (P4): thêm scope branch (root NULL + branch của zone).
 */
@Repository
public interface CertificateTemplateRepository extends JpaRepository<CertificateTemplate, Integer> {

    /**
     * List theo scope (branch delegation):
     *   - root caller (branchId = null) -> chỉ mẫu trung tâm (branch_id IS NULL).
     *   - zone caller (branchId = zoneId) -> mẫu của zone + mẫu trung tâm (fallback).
     * KHÔNG lộ mẫu của zone anh em (branch khác).
     */
    @Query("""
            SELECT t FROM CertificateTemplate t
            WHERE t.rootTenantId = :root
              AND (t.branchId IS NULL OR t.branchId = :branchId)
            ORDER BY t.createdAt DESC
            """)
    List<CertificateTemplate> findInScope(@Param("root") Integer root, @Param("branchId") Integer branchId);

    @Query("""
            SELECT t FROM CertificateTemplate t
            WHERE t.rootTenantId = :root
              AND (t.branchId IS NULL OR t.branchId = :branchId)
              AND t.status = :status
            ORDER BY t.createdAt DESC
            """)
    List<CertificateTemplate> findInScopeByStatus(@Param("root") Integer root,
                                                  @Param("branchId") Integer branchId,
                                                  @Param("status") String status);

    /**
     * OWN scope cho update/delete: chỉ khớp mẫu caller SỞ HỮU.
     *   - root (branchId null) -> chỉ mẫu branch_id IS NULL.
     *   - zone -> chỉ mẫu branch_id = zoneId.
     * Chặn zone sửa mẫu trung tâm (inherited) hoặc mẫu zone anh em.
     */
    @Query("""
            SELECT t FROM CertificateTemplate t
            WHERE t.id = :id AND t.rootTenantId = :root
              AND ((:branchId IS NULL AND t.branchId IS NULL) OR t.branchId = :branchId)
            """)
    Optional<CertificateTemplate> findByIdAndOwnScope(@Param("id") Integer id,
                                                      @Param("root") Integer root,
                                                      @Param("branchId") Integer branchId);

    /** READ theo rootTenantId (issuance + preview) — thấy cả mẫu branch lẫn root. */
    Optional<CertificateTemplate> findByIdAndRootTenantId(Integer id, Integer rootTenantId);
}
