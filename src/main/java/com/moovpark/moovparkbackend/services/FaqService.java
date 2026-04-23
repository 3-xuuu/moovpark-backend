package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Faq;
import java.util.List;

public interface FaqService {
    List<Faq> getPublicFaqs(Integer partnerId);
    List<Faq> getAdminFaqs(Integer partnerId);
    Faq createFaq(Faq faq);
    Faq updateFaq(Integer id, Faq faq);
    void deleteFaq(Integer id);
}
