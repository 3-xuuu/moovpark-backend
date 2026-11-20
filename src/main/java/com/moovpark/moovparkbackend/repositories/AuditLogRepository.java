package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    /** SYSTEM_ADMIN xem toàn hệ thống. Sort truyền qua Pageable (occurredAt desc từ controller). */
    Page<AuditLog> findAllByOrderByOccurredAtDesc(Pageable pageable);

    /**
     * Lọc theo root tenant — dùng chung cho 2 nơi:
     *   1. SYSTEM_ADMIN filter theo 1 partner cụ thể.
     *   2. Chủ tenant tự xem audit log của mình (luôn truyền rootPartnerId của
     *      chính họ, KHÔNG cho xem chéo tenant khác).
     */
    Page<AuditLog> findByRootPartnerIdOrderByOccurredAtDesc(Integer rootPartnerId, Pageable pageable);
}
