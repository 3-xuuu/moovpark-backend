package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * WHY mọi truy vấn theo người đều mang {@code subjectType}: {@code staffId} chỉ
 * duy nhất TRONG một bảng — staff #5 và teacher #5 cùng tồn tại. Bỏ subjectType
 * ra khỏi điều kiện là trộn lương của hai người khác nhau.
 */
@Repository
public interface PayrollItemRepository extends JpaRepository<PayrollItem, Integer> {

    interface BranchTrendRow {
        Integer getBranchId();
        LocalDate getBucket();
        BigDecimal getValue();
    }

    @Query(value = """
            SELECT i.partner_id AS branchId, p.period AS bucket,
                   COALESCE(SUM(CASE WHEN i.item_type = 'DEDUCTION' THEN -ABS(i.amount) ELSE i.amount END), 0) AS value
            FROM payroll_items i
            JOIN payroll_periods p ON p.id = i.period_id
            WHERE (p.partner_id = :rootId OR p.partner_id IN (:branchIds))
              AND i.partner_id IN (:branchIds)
              AND p.status IN ('LOCKED', 'APPROVED', 'PAID')
              AND p.period BETWEEN :fromMonth AND :toMonth
            GROUP BY i.partner_id, p.period
            ORDER BY i.partner_id, p.period
            """, nativeQuery = true)
    List<BranchTrendRow> staffCostTrend(@Param("rootId") Integer rootId,
                                        @Param("branchIds") Collection<Integer> branchIds,
                                        @Param("fromMonth") LocalDate fromMonth,
                                        @Param("toMonth") LocalDate toMonth);

    interface BranchAmountRow {
        Integer getBranchId();
        BigDecimal getCurValue();
        BigDecimal getPrevValue();
    }

    @Query(value = """
            SELECT i.partner_id AS branchId,
                   COALESCE(SUM(i.amount) FILTER (WHERE p.period BETWEEN :fromMonth AND :toMonth), 0) AS curValue,
                   COALESCE(SUM(i.amount) FILTER (WHERE p.period BETWEEN :prevFromMonth AND :prevToMonth), 0) AS prevValue
            FROM payroll_items i
            JOIN payroll_periods p ON p.id = i.period_id
            WHERE i.partner_id IN (:branchIds)
              AND p.status IN ('LOCKED', 'APPROVED', 'PAID')
              AND p.period BETWEEN :prevFromMonth AND :toMonth
            GROUP BY i.partner_id
            """, nativeQuery = true)
    List<BranchAmountRow> aggregateCostByBranch(
            @Param("branchIds") Collection<Integer> branchIds,
            @Param("prevFromMonth") LocalDate prevFromMonth,
            @Param("prevToMonth") LocalDate prevToMonth,
            @Param("fromMonth") LocalDate fromMonth,
            @Param("toMonth") LocalDate toMonth);

    /** TC-E-18: staff cost restricted to one currency (no conversion). */
    @Query(value = """
            SELECT i.partner_id AS branchId,
                   COALESCE(SUM(i.amount) FILTER (WHERE p.period BETWEEN :fromMonth AND :toMonth), 0) AS curValue,
                   COALESCE(SUM(i.amount) FILTER (WHERE p.period BETWEEN :prevFromMonth AND :prevToMonth), 0) AS prevValue
            FROM payroll_items i
            JOIN payroll_periods p ON p.id = i.period_id
            WHERE i.partner_id IN (:branchIds)
              AND p.status IN ('LOCKED', 'APPROVED', 'PAID')
              AND p.period BETWEEN :prevFromMonth AND :toMonth
              AND i.currency = :currency
            GROUP BY i.partner_id
            """, nativeQuery = true)
    List<BranchAmountRow> aggregateCostByBranch(
            @Param("branchIds") Collection<Integer> branchIds,
            @Param("prevFromMonth") LocalDate prevFromMonth,
            @Param("prevToMonth") LocalDate prevToMonth,
            @Param("fromMonth") LocalDate fromMonth,
            @Param("toMonth") LocalDate toMonth,
            @Param("currency") String currency);

    List<PayrollItem> findByPeriodIdOrderByStaffIdAscItemTypeAsc(Integer periodId);

    /** Dòng lương của một người ở nhiều kỳ — bản batch cho "Phiếu lương của tôi". */
    List<PayrollItem> findByPeriodIdInAndSubjectTypeAndStaffIdOrderByPeriodIdAscItemTypeAsc(
            java.util.Collection<Integer> periodIds,
            com.moovpark.moovparkbackend.models.enums.PayrollSubjectType subjectType, Integer staffId);

    List<PayrollItem> findByPeriodIdAndSubjectTypeAndStaffIdOrderByItemTypeAsc(
            Integer periodId, PayrollSubjectType subjectType, Integer staffId);

    Optional<PayrollItem> findByPeriodIdAndSubjectTypeAndStaffIdAndItemType(
            Integer periodId, PayrollSubjectType subjectType, Integer staffId, PayrollItemType itemType);

    List<PayrollItem> findByPeriodIdAndItemType(Integer periodId, PayrollItemType itemType);

    /**
     * Các kỳ mà chính chủ thể này có dòng lương, lọc theo trạng thái kỳ.
     *
     * <p>WHY join sang PayrollPeriod ngay trong query thay vì lọc ở service:
     * người xem chỉ được thấy kỳ đã chốt (APPROVED/PAID). Trả về id kỳ DRAFT rồi
     * mới lọc ở tầng trên nghĩa là số đang sửa dở đã kịp ra khỏi repository —
     * chỉ cần một lời gọi quên lọc là lộ.</p>
     */
    @Query("""
            SELECT p FROM PayrollPeriod p
            WHERE p.status IN :statuses
              AND EXISTS (
                  SELECT 1 FROM PayrollItem i
                  WHERE i.periodId = p.id
                    AND i.subjectType = :subjectType
                    AND i.staffId = :subjectId
              )
            ORDER BY p.period DESC
            """)
    List<com.moovpark.moovparkbackend.models.PayrollPeriod> findVisiblePeriodsForSubject(
            @Param("subjectType") PayrollSubjectType subjectType,
            @Param("subjectId") Integer subjectId,
            @Param("statuses") Collection<PayrollPeriodStatus> statuses);

    /**
     * Da co dong luong sinh tu dung su kien nguon nay chua.
     *
     * <p>Chan tra hoa hong hai lan khi ky luong duoc generate lai (thao tac idempotent
     * theo thiet ke). Index {@code ux_payroll_item_source} chan o tang DB; kiem tra o
     * day de khong insert-roi-catch.</p>
     */
    List<PayrollItem> findByPeriodIdAndAllowanceIdIsNotNull(Integer periodId);

    List<PayrollItem> findByPeriodIdAndRuleIdIsNotNull(Integer periodId);

    List<PayrollItem> findByPeriodIdAndSourceType(Integer periodId, String sourceType);

    boolean existsByItemTypeAndSourceTypeAndSourceRefId(
            PayrollItemType itemType, String sourceType, Long sourceRefId);

    void deleteByPeriodId(Integer periodId);

    /** Currency evidence uses the exact outer range and statuses of the cost aggregate. */
    @Query(value = """
            SELECT i.currency, COUNT(*)
            FROM payroll_items i
            JOIN payroll_periods p ON p.id = i.period_id
            WHERE i.partner_id IN (:branchIds)
              AND p.status IN ('LOCKED', 'APPROVED', 'PAID')
              AND p.period BETWEEN :prevFromMonth AND :toMonth
            GROUP BY i.currency
            """, nativeQuery = true)
    List<Object[]> currencyGroupsForExecutiveCost(
            @Param("branchIds") Collection<Integer> branchIds,
            @Param("prevFromMonth") LocalDate prevFromMonth,
            @Param("toMonth") LocalDate toMonth);
}
