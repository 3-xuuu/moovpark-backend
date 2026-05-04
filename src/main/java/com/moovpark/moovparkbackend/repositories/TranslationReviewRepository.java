package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TranslationReviewRepository extends JpaRepository<TranslationReview, Integer> {

    /**
     * Lookup review row hien tai cho 1 (entity_type, entity_id, field_name).
     * Dung de upsert: listener tim row → update neu co, insert neu chua.
     */
    Optional<TranslationReview> findByEntityTypeAndEntityIdAndFieldName(
            String entityType, Integer entityId, String fieldName);

    /**
     * List review theo partner + status — dung cho FE Translation Review page.
     * SYSTEM_ADMIN co the truyen partnerId=null de xem all.
     */
    List<TranslationReview> findByPartnerIdAndStatusOrderByCreatedAtDesc(
            Integer partnerId, TranslationStatus status);

    List<TranslationReview> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    List<TranslationReview> findByStatusOrderByCreatedAtDesc(TranslationStatus status);

    /** Count pending reviews — dung cho badge sidebar. */
    long countByPartnerIdAndStatus(Integer partnerId, TranslationStatus status);

    @Query("SELECT COUNT(r) FROM TranslationReview r WHERE r.status = :status")
    long countByStatus(TranslationStatus status);
}
