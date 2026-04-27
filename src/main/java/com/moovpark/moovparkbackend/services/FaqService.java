package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Faq;
import java.util.List;

public interface FaqService {
    /**
     * Public — visitor xem FAQ tren landing.
     * @param lang target lang code → localize question/answer qua LocalizationHelper.pick.
     *             Null → default vi.
     */
    List<Faq> getPublicFaqs(Integer partnerId, String lang);

    /** Admin xem nguyen ban (source) → khong localize. */
    List<Faq> getAdminFaqs(Integer partnerId);

    Faq createFaq(Faq faq);
    Faq updateFaq(Integer id, Faq faq);
    void deleteFaq(Integer id);
}
