package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollAdvance;
import com.moovpark.moovparkbackend.models.enums.PayrollAdvanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface PayrollAdvanceRepository extends JpaRepository<PayrollAdvance, Integer> {

    List<PayrollAdvance> findByTeacherIdOrderByRequestedAtDesc(Integer teacherId);

    List<PayrollAdvance> findByPartnerIdInOrderByRequestedAtDesc(Collection<Integer> partnerIds);

    /** Tổng đã xin hoặc đã chi trong tháng: phần này không xin lại được. */
    @Query("""
            SELECT COALESCE(SUM(a.amount), 0) FROM PayrollAdvance a
            WHERE a.partnerId = :partnerId AND a.teacherId = :teacherId AND a.period = :period
              AND a.status IN :statuses
            """)
    BigDecimal sumAmount(@Param("partnerId") Integer partnerId, @Param("teacherId") Integer teacherId,
                         @Param("period") LocalDate period, @Param("statuses") Collection<PayrollAdvanceStatus> statuses);

    /** Khoản đã chi mà kỳ {@code periodId} phải trừ: chưa trừ ở kỳ nào, hoặc đã gắn vào chính kỳ này (tạo lại kỳ). */
    @Query("""
            SELECT a FROM PayrollAdvance a
            WHERE a.partnerId = :partnerId AND a.status = com.moovpark.moovparkbackend.models.enums.PayrollAdvanceStatus.PAID
              AND a.period <= :period AND (a.settledPeriodId IS NULL OR a.settledPeriodId = :periodId)
            """)
    List<PayrollAdvance> findToSettle(@Param("partnerId") Integer partnerId, @Param("period") LocalDate period,
                                      @Param("periodId") Integer periodId);
}
