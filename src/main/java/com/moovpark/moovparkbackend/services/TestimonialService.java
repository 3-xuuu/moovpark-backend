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
}
