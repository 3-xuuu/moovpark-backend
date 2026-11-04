package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmQuoteApproval;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalDecision;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalLevel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CrmQuoteApprovalRepository extends JpaRepository<CrmQuoteApproval, Long> {

    List<CrmQuoteApproval> findByQuoteIdOrderByDecidedAtDescIdDesc(Integer quoteId);

    /** Quyết định gần nhất của một cấp trong ĐÚNG revision hiện tại; approval của bản cũ không được tính. */
    Optional<CrmQuoteApproval> findFirstByQuoteIdAndQuoteRevisionAndLevelAndDecisionOrderByDecidedAtDescIdDesc(
            Integer quoteId, Integer quoteRevision, CrmQuoteApprovalLevel level, CrmQuoteApprovalDecision decision);
}
