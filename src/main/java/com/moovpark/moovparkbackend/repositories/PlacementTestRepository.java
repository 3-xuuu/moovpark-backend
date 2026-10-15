package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PlacementTest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PlacementTestRepository extends JpaRepository<PlacementTest, Integer> {

    List<PlacementTest> findByLeadIdOrderByScheduledAtDescIdDesc(Integer leadId);

    /**
     * Kiểm tra đầu vào ĐÃ CHẤM THEO KHUNG của các lead đã thành đơn đăng ký của học viên này, mới nhất trước — mốc đầu vào ("kỳ 0")
     * của học bạ (docs/VONG_DOI_HOC_VIEN_PLAN.md §4.4).
     */
    @Query("""
            SELECT t FROM PlacementTest t
            WHERE t.status = com.moovpark.moovparkbackend.models.enums.PlacementTestStatus.COMPLETED
              AND t.frameworkId IS NOT NULL AND t.resultCalc IS NOT NULL
              AND t.leadId IN (SELECT r.leadId FROM RegistrationRequest r WHERE r.studentId = :studentId AND r.leadId IS NOT NULL)
            ORDER BY t.completedAt DESC
            """)
    List<PlacementTest> findScoredForStudent(@Param("studentId") Integer studentId);

    /** Test sắp diễn ra mà chưa nhắc (AdmissionReminderJob). Giờ so theo giờ máy chủ, cùng hệ với scheduled_at. */
    @Query("""
            SELECT t FROM PlacementTest t
            WHERE t.status = com.moovpark.moovparkbackend.models.enums.PlacementTestStatus.SCHEDULED
              AND t.reminderSentAt IS NULL AND t.scheduledAt > :from AND t.scheduledAt <= :to
            """)
    List<PlacementTest> findRemindable(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Số lead (trong danh sách) đã từng được đặt lịch kiểm tra đầu vào, không tính lịch đã huỷ. KPI phễu tuyển sinh. */
    @Query("""
            SELECT COUNT(DISTINCT t.leadId) FROM PlacementTest t
            WHERE t.leadId IN :leadIds AND t.status <> com.moovpark.moovparkbackend.models.enums.PlacementTestStatus.CANCELLED
            """)
    long countLeadsWithTest(@Param("leadIds") java.util.Collection<Integer> leadIds);

    /** Test chưa diễn ra trong cây tenant (chi nhánh: chỉ node mình), cho màn lịch. */
    @Query("""
            SELECT t FROM PlacementTest t
            WHERE t.rootTenantId = :rootId AND (:branchId IS NULL OR t.partnerId = :branchId)
              AND t.status = com.moovpark.moovparkbackend.models.enums.PlacementTestStatus.SCHEDULED
              AND t.scheduledAt >= :from
            ORDER BY t.scheduledAt ASC
            """)
    List<PlacementTest> findUpcoming(@Param("rootId") Integer rootId, @Param("branchId") Integer branchId,
                                     @Param("from") LocalDateTime from);
}
