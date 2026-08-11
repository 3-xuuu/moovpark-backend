package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollItemRepository extends JpaRepository<PayrollItem, Integer> {

    List<PayrollItem> findByPeriodIdOrderByStaffIdAscItemTypeAsc(Integer periodId);

    List<PayrollItem> findByPeriodIdAndStaffIdOrderByItemTypeAsc(Integer periodId, Integer staffId);

    Optional<PayrollItem> findByPeriodIdAndStaffIdAndItemType(Integer periodId, Integer staffId, PayrollItemType itemType);

    /** Payslip của chính staff, xuyên suốt các kỳ đã PAID/APPROVED — dùng cho [STAFF] xem lương mình. */
    List<PayrollItem> findByStaffIdOrderByPeriodIdDesc(Integer staffId);

    void deleteByPeriodId(Integer periodId);
}
