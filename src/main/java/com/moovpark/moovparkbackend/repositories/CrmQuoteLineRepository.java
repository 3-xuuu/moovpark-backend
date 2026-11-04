package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmQuoteLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmQuoteLineRepository extends JpaRepository<CrmQuoteLine, Long> {

    List<CrmQuoteLine> findByQuoteIdOrderBySortOrderAscIdAsc(Integer quoteId);

    void deleteByQuoteId(Integer quoteId);
}
