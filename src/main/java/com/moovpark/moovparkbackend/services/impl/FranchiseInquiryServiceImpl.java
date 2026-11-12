package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.CreateFranchiseInquiryRequest;
import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.UpdateFranchiseInquiryStatusRequest;
import com.moovpark.moovparkbackend.dto.response.FranchiseInquiryResponses.FranchiseInquiryResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.FranchiseInquiry;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FranchiseInquiryStatus;
import com.moovpark.moovparkbackend.repositories.FranchiseInquiryRepository;
import com.moovpark.moovparkbackend.repositories.FranchisePageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.FranchiseInquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FranchiseInquiryServiceImpl implements FranchiseInquiryService {

    private final FranchiseInquiryRepository repository;
    // Luật "trang public còn mở" — dùng chung với trang tenant và claim JWT hasWebsite.
    private final com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    private final PartnerRepository partnerRepository;
    private final FranchisePageRepository franchisePageRepository;

    @Override
    @Transactional
    public String submitInquiry(String slug, CreateFranchiseInquiryRequest request) {
        // Trang "cơ hội nhượng quyền" là một trang của website tenant → tạm ngưng thì form
        // cũng đóng (cùng luật với vé cổng / form tư vấn / đăng ký sự kiện / đánh giá).
        Partner partner = publicWebsitePolicy.requireOpenPublicSite(slug);

        FranchiseInquiry entity = FranchiseInquiry.builder()
                .partnerId(partner.getId())
                .name(request.name())
                .phone(request.phone())
                .email(request.email())
                .country(request.country())
                .province(request.province())
                .investmentCapital(request.investmentCapital())
                .message(request.message())
                .source(request.source())
                .status(FranchiseInquiryStatus.PENDING)
                .build();

        repository.save(entity);

        // Gate download: chỉ trả URL cẩm nang SAU khi đã lưu lead.
        return guideUrlOf(partner);
    }

    @Override
    @Transactional(readOnly = true)
    public String guideUrl(String slug) {
        return guideUrlOf(publicWebsitePolicy.requireOpenPublicSite(slug));
    }

    private String guideUrlOf(Partner partner) {
        return franchisePageRepository.findByPartnerId(partner.getId())
                .map(fp -> fp.getGuideFileUrl())
                .filter(url -> url != null && !url.isBlank())
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FranchiseInquiryResponse> getInquiries(int partnerId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return repository.findAllByPartnerId(partnerId, pageable).map(f -> FranchiseInquiryResponse.builder()
                .id(f.getId())
                .name(f.getName())
                .phone(f.getPhone())
                .email(f.getEmail())
                .country(f.getCountry())
                .province(f.getProvince())
                .investmentCapital(f.getInvestmentCapital())
                .message(f.getMessage())
                .source(f.getSource())
                .status(f.getStatus().name())
                .createdAt(f.getCreatedAt() != null ? f.getCreatedAt().toString() : null)
                .build());
    }

    @Override
    @Transactional
    public void updateStatus(Integer id, int partnerId, UpdateFranchiseInquiryStatusRequest request) {
        FranchiseInquiry inquiry = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Franchise inquiry not found"));

        // Cho phep root xu ly ca lead cua zone con → guard theo quan he cha-con.
        boolean owns = inquiry.getPartnerId().equals(partnerId)
                || partnerRepository.existsByIdAndParentId(inquiry.getPartnerId(), partnerId);
        if (!owns) {
            throw new BusinessException("You do not have permission to update this inquiry");
        }

        inquiry.setStatus(FranchiseInquiryStatus.valueOf(request.status()));
        repository.save(inquiry);
    }
}
