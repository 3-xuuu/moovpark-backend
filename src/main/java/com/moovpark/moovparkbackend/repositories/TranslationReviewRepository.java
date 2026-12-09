package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /** Mọi hàng của một nhóm tenant (root + chi nhánh): dùng để tính trạng thái dịch cả site bằng một câu truy vấn. */
    List<TranslationReview> findByPartnerIdIn(java.util.Collection<Integer> partnerIds);

    /** Hàng theo loại entity: nội dung hệ thống (Academy, gói dịch vụ) không gắn tenant nào nên không lọc được theo partner. */
    List<TranslationReview> findByEntityTypeIn(java.util.Collection<String> entityTypes);

    /** Count pending reviews — dung cho badge sidebar. */
    long countByPartnerIdAndStatus(Integer partnerId, TranslationStatus status);

    @Query("SELECT COUNT(r) FROM TranslationReview r WHERE r.status = :status")
    long countByStatus(TranslationStatus status);

    /**
     * Paginated review list — flexible filter (partnerId nullable cho SYSTEM_ADMIN, status nullable).
     *
     * WHY 1 query duy nhat thay vi 4 method ifs cu?
     *   → Cleaner: 1 contract, 1 plan cache. JPQL conditional :param IS NULL cho phep
     *     compose filter linh hoat.
     * WHY KHONG 2-query pattern (giong Student)?
     *   → TranslationReview entity flat — khong co JOIN FETCH lazy collection. Single
     *     query Page<Entity> chay dung, khong multiplication.
     * WHY search vao sourceText + entityType?
     *   → Admin thuong tim "review nao chua duyet cho event #5" → search "event 5"
     *     match entityType + entityId.
     */
    @Query("""
            SELECT r FROM TranslationReview r
            WHERE (:partnerId IS NULL OR r.partnerId = :partnerId)
              AND (:status    IS NULL OR r.status    = :status)
              AND (:search = '' OR
                   LOWER(r.sourceText) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(r.entityType) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(r.fieldName)  LIKE LOWER(CONCAT('%', :search, '%')) OR
                   CAST(r.entityId AS string) LIKE CONCAT('%', :search, '%'))
            ORDER BY r.createdAt DESC
            """)
    Page<TranslationReview> pageReviews(
            @Param("partnerId") Integer partnerId,
            @Param("status") TranslationStatus status,
            @Param("search") String search,
            Pageable pageable);
}
