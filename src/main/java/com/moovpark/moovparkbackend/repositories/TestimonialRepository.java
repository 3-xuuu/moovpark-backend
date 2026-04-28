package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Testimonial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TestimonialRepository extends JpaRepository<Testimonial, Integer> {

    /** Public: chi lay isActive=true, sap xep theo displayOrder. */
    List<Testimonial> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);

    /** Admin: lay tat ca (ke ca hidden). */
    List<Testimonial> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);
}
