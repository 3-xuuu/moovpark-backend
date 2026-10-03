package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SatisfactionFeedbackClassification;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSourceType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SatisfactionFeedbackClassificationRepository
        extends JpaRepository<SatisfactionFeedbackClassification, Integer> {

    boolean existsBySourceTypeAndSourceId(SatisfactionSourceType sourceType, String sourceId);
}
