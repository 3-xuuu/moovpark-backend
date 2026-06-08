package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface AcademicProgramRepository extends JpaRepository<AcademicProgram, Integer> {
    @Query("SELECT p FROM AcademicProgram p WHERE p.partnerId = :partnerId OR p.partner.parentId = :partnerId")
    List<AcademicProgram> findByPartnerId(@Param("partnerId") Integer partnerId);
    List<AcademicProgram> findByPartnerIdIn(List<Integer> partnerIds);
    @Query("SELECT p FROM AcademicProgram p WHERE p.id = :id AND (p.partnerId = :partnerId OR p.partner.parentId = :partnerId)")
    Optional<AcademicProgram> findByIdAndPartnerId(@Param("id") Integer id, @Param("partnerId") Integer partnerId);

    /**
     * Membership THUẦN (KHÔNG cascade cha→con) — dùng cho teacher scope.
     * WHY tách khỏi {@link #findByIdAndPartnerId}: cái kia có nhánh
     * {@code partner.parentId = :partnerId} → teacher (partnerId=root) sẽ với được
     * program của mọi zone con. Bản In chỉ khớp đúng tập {root ∪ zone-assigned}.
     */
    Optional<AcademicProgram> findByIdAndPartnerIdIn(Integer id, List<Integer> partnerIds);

    /**
     * Dem chuong trinh trong pham vi 1 tenant root (root + zone con) — quota enforcement.
     * Mirror scope cua findByPartnerId (CourseRepository.countByRootScope cung pattern).
     */
    @Query("""
            SELECT COUNT(p) FROM AcademicProgram p
            WHERE p.partnerId = :rootId
               OR p.partnerId IN (SELECT c.id FROM Partner c WHERE c.parentId = :rootId)
            """)
    long countByRootScope(@Param("rootId") Integer rootId);

    /** Partial UPDATE i18n — xem chi tiet lyly do trong FaqRepository.updateQuestionI18n. */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademicProgram p SET p.nameI18n = :i18n WHERE p.id = :id")
    int updateNameI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademicProgram p SET p.descriptionI18n = :i18n WHERE p.id = :id")
    int updateDescriptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
