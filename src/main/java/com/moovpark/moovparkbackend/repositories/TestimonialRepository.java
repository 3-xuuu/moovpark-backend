package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Testimonial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;

@Repository
public interface TestimonialRepository extends JpaRepository<Testimonial, Integer> {

    /** Public: chi lay isActive=true, sap xep theo displayOrder. */
    List<Testimonial> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);

    /** Admin: lay tat ca (ke ca hidden). */
    List<Testimonial> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    List<Testimonial> findByPartnerIdInAndSourceAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(
            List<Integer> partnerIds, String source, LocalDateTime from);

    /** Partial UPDATE i18n — xem FaqRepository.updateQuestionI18n. */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Testimonial t SET t.customerRoleI18n = :i18n WHERE t.id = :id")
    int updateCustomerRoleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Testimonial t SET t.contentI18n = :i18n WHERE t.id = :id")
    int updateContentI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
