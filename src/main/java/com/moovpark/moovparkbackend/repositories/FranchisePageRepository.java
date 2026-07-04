package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.FranchisePage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Map;
import java.util.Optional;

public interface FranchisePageRepository extends JpaRepository<FranchisePage, Integer> {

    Optional<FranchisePage> findByPartnerId(Integer partnerId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE FranchisePage f SET f.heroTitleI18n = :i18n WHERE f.id = :id")
    int updateHeroTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE FranchisePage f SET f.heroSubtitleI18n = :i18n WHERE f.id = :id")
    int updateHeroSubtitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE FranchisePage f SET f.contentI18n = :i18n WHERE f.id = :id")
    int updateContentI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE FranchisePage f SET f.ctaHeadingI18n = :i18n WHERE f.id = :id")
    int updateCtaHeadingI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
