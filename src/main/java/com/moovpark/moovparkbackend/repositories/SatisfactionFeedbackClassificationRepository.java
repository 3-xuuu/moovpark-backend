package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SatisfactionFeedbackClassification;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;

public interface SatisfactionFeedbackClassificationRepository
        extends JpaRepository<SatisfactionFeedbackClassification, Integer> {

    boolean existsBySourceTypeAndSourceId(SatisfactionSourceType sourceType, String sourceId);

    @Query("""
            SELECT classification.sourceId
            FROM SatisfactionFeedbackClassification classification
            WHERE classification.sourceType = :sourceType
              AND classification.sourceId IN :sourceIds
            """)
    List<String> findExistingSourceIds(@Param("sourceType") SatisfactionSourceType sourceType,
                                       @Param("sourceIds") List<String> sourceIds);

    List<SatisfactionFeedbackClassification> findByRootTenantIdAndStatusAndFeedbackAtGreaterThanEqualAndFeedbackAtLessThanOrderByFeedbackAtAsc(
            Integer rootId, String status, LocalDateTime from, LocalDateTime to);

    List<SatisfactionFeedbackClassification> findByRootTenantIdAndBranchIdAndStatusAndFeedbackAtGreaterThanEqualAndFeedbackAtLessThanOrderByFeedbackAtAsc(
            Integer rootId, Integer branchId, String status, LocalDateTime from, LocalDateTime to);
}
