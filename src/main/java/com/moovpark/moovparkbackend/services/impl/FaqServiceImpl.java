package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.repositories.FaqRepository;
import com.moovpark.moovparkbackend.services.FaqService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FaqServiceImpl implements FaqService {

    private final FaqRepository faqRepository;

    @Override
    public List<Faq> getPublicFaqs(Integer partnerId) {
        return faqRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true);
    }

    @Override
    public List<Faq> getAdminFaqs(Integer partnerId) {
        return faqRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public Faq createFaq(Faq faq) {
        return faqRepository.save(faq);
    }

    @Override
    @Transactional
    public Faq updateFaq(Integer id, Faq faq) {
        Faq existing = faqRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("FAQ not found"));
        
        if (faq.getQuestion() != null) existing.setQuestion(faq.getQuestion());
        if (faq.getAnswer() != null) existing.setAnswer(faq.getAnswer());
        if (faq.getDisplayOrder() != null) existing.setDisplayOrder(faq.getDisplayOrder());
        if (faq.getIsActive() != null) existing.setIsActive(faq.getIsActive());
        
        return faqRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteFaq(Integer id) {
        faqRepository.deleteById(id);
    }
}
