package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CourseData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface CourseDataRepository extends JpaRepository<CourseData, Integer> {

    List<CourseData> findByPartnerId(Integer partnerId);

    List<CourseData> findByPartnerIdAndIsActiveTrue(Integer partnerId);
    List<CourseData> findByPartnerIdInAndIsActiveTrue(List<Integer> partnerIds);

    Optional<CourseData> findByIdAndPartnerId(Integer id, Integer partnerId);

    @Query("""
            SELECT cd FROM CourseData cd
            LEFT JOIN FETCH cd.course
            WHERE cd.partnerId = :partnerId
            ORDER BY cd.createdAt DESC
            """)
    List<CourseData> findWithCourseByPartnerId(@Param("partnerId") Integer partnerId);

    /**
     * Partial UPDATE i18n cot — concurrent-safe, mirror pattern Event.updateTitleI18n.
     * CurrentlyCourseData chi co 1 field translatable (introduction) → khong race nhung
     * giu pattern dong nhat de tuong lai mo rong (vd: themKhau).
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE CourseData cd SET cd.introductionI18n = :i18n WHERE cd.id = :id")
    int updateIntroductionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT cd FROM CourseData cd WHERE cd.id = :id")
    Optional<CourseData> findByIdForTranslationUpdate(@Param("id") Integer id);
}
