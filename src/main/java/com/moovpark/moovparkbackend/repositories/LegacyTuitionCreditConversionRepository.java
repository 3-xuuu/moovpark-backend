package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LegacyTuitionCreditConversion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface LegacyTuitionCreditConversionRepository extends JpaRepository<LegacyTuitionCreditConversion,Integer> {
    List<LegacyTuitionCreditConversion> findByTopupIdOrderByPointLedgerIdAsc(Integer topupId);
    Optional<LegacyTuitionCreditConversion> findByTopupIdAndQuoteHash(Integer topupId,String quoteHash);
}
