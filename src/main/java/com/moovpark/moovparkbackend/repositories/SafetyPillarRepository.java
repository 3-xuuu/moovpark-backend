package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SafetyPillar;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface SafetyPillarRepository extends JpaRepository<SafetyPillar, Integer> {
    List<SafetyPillar> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);
    List<SafetyPillar> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    /** Partial UPDATE i18n — xem FaqRepository.updateQuestionI18n. */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE SafetyPillar s SET s.titleI18n = :i18n WHERE s.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE SafetyPillar s SET s.descriptionI18n = :i18n WHERE s.id = :id")
    int updateDescriptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
