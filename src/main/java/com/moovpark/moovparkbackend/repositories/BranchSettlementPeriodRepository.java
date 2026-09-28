package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.BranchSettlementPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BranchSettlementPeriodRepository extends JpaRepository<BranchSettlementPeriod, Long> {

    /** Các kỳ ĐÃ CHỐT của cả cây trong một tháng — root mở bảng đối soát. */
    List<BranchSettlementPeriod> findAllByRootIdAndPeriod(Integer rootId, String period);

    /** Kỳ của một chi nhánh trong một tháng. Rỗng = kỳ còn mở. */
    Optional<BranchSettlementPeriod> findByBranchIdAndPeriod(Integer branchId, String period);

    /** Lịch sử của một chi nhánh, mới nhất trước — chi nhánh xem lại các kỳ đã chốt. */
    List<BranchSettlementPeriod> findAllByBranchIdOrderByPeriodDesc(Integer branchId);
}
