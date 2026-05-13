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

    /** Partial UPDATE i18n — xem chi tiet lyly do trong FaqRepository.updateQuestionI18n. */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademicProgram p SET p.nameI18n = :i18n WHERE p.id = :id")
    int updateNameI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademicProgram p SET p.descriptionI18n = :i18n WHERE p.id = :id")
    int updateDescriptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
