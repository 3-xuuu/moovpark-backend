package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Testimonial;
import java.util.List;

public interface TestimonialService {

    /**
     * Public — visitor xem testimonials tren landing.
     * @param lang target lang code → localize customerRole / content qua LocalizationHelper.pick.
     *             Null → default vi.
     */
    List<Testimonial> getPublicTestimonials(Integer partnerId, String lang);

    /** Admin — xem nguyen ban (source) khong localize de chinh sua. */
    List<Testimonial> getAdminTestimonials(Integer partnerId);

    Testimonial createTestimonial(Testimonial testimonial);
    Testimonial updateTestimonial(Integer id, Testimonial testimonial);
    void deleteTestimonial(Integer id);

    /**
     * Public endpoint: visitor submit review tu landing page.
     *
     * WHY tach method rieng (khong reuse createTestimonial)?
     *   → 1) Force source=CUSTOMER va isActive=false bat ke client gui gi
     *        — bao mat: tranh visitor cheat field nay de tu duyet.
     *     2) Validate strict hon (email format, content min length, rate-limit
     *        truong lai).
     */
    Testimonial submitCustomerReview(Integer partnerId, Testimonial review);
}
