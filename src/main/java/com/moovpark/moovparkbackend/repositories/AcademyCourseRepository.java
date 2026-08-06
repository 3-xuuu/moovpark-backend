package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyCourse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface AcademyCourseRepository extends JpaRepository<AcademyCourse, Integer> {

    Optional<AcademyCourse> findBySlug(String slug);

    /** Admin: toàn bộ khoá global của MoovPark (partnerId NULL). */
    List<AcademyCourse> findByPartnerIdIsNullOrderBySortOrderAscIdDesc();

    /** Admin: khoá riêng của 1 tenant (Phase 7). */
    List<AcademyCourse> findByPartnerIdOrderBySortOrderAscIdDesc(Integer partnerId);

    /** Public catalog: chỉ khoá global đã publish. */
    List<AcademyCourse> findByIsPublishedTrueAndPartnerIdIsNullOrderBySortOrderAscIdDesc();

    /** Cổng onboarding Phase 5: khoá bắt buộc đang publish. */
    List<AcademyCourse> findByIsMandatoryTrueAndIsPublishedTrueAndPartnerIdIsNull();

    // ─────────── Partial i18n update ───────────
    // WHY targeted UPDATE thay vì load-modify-save?
    //   TranslationListener fan-out mỗi field 1 thread. Load cả entity rồi save
    //   sẽ khiến thread sau ghi đè i18n của thread trước bằng snapshot cũ (data
    //   loss). Mỗi UPDATE chỉ chạm đúng 1 cột → row-lock serialize an toàn.

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyCourse c SET c.titleI18n = :i18n WHERE c.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyCourse c SET c.summaryI18n = :i18n WHERE c.id = :id")
    int updateSummaryI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyCourse c SET c.descriptionI18n = :i18n WHERE c.id = :id")
    int updateDescriptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
