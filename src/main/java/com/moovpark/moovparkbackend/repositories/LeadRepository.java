package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LeadRepository extends JpaRepository<Lead, Integer> {

    /**
     * Toàn bộ lead của tenant (root + zone con) — chủ trường xem cả phòng.
     * Gom zone con giống {@code FranchiseInquiryRepository}.
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE l.partnerId = :partnerId
               OR l.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY l.updatedAt DESC
            """)
    List<Lead> findAllByRootScope(@Param("partnerId") Integer partnerId);

    /** Lead của một SALES cụ thể (trong phạm vi tenant) — SALES chỉ thấy của mình. */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.partnerId = :partnerId
                   OR l.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.assignedStaffId = :staffId
            ORDER BY l.updatedAt DESC
            """)
    List<Lead> findAllByRootScopeAndStaff(@Param("partnerId") Integer partnerId,
                                          @Param("staffId") Integer staffId);

    /**
     * Lead CHƯA GÁN trong phạm vi tenant — nguồn cho cột "Chưa gán" ở kanban.
     *
     * <p>WHY: lead từ intake public có {@code assignedStaffId = null} nên không lọt
     * vào {@link #findAllByRootScopeAndStaff} → SALES không bao giờ thấy. Thiếu query
     * này thì lead public nằm chết chờ chủ trường gán tay.</p>
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.partnerId = :partnerId
                   OR l.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.assignedStaffId IS NULL
            ORDER BY l.createdAt DESC
            """)
    List<Lead> findUnassignedByRootScope(@Param("partnerId") Integer partnerId);

    /** Đếm theo stage cho 1 SALES — nguồn convert-rate KPI (Phase 3). */
    long countByAssignedStaffIdAndStage(Integer assignedStaffId, LeadStage stage);
}
